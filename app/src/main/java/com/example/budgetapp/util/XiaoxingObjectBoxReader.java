package com.example.budgetapp.util;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 读取小星 ObjectBox/LMDB 快照中的模型元数据，并按 FlatBuffers 解码实体记录。
 * 逻辑与参考实现 export_objectbox.py 保持一致。
 */
public final class XiaoxingObjectBoxReader {

    public enum ValueType {
        BOOLEAN,
        INTEGER,
        LONG,
        FLOAT,
        DOUBLE,
        STRING,
        BYTE_VECTOR,
        NULL
    }

    public static final class PropertyDef {
        public long uid;
        public int id;
        public String name;
        public int type;
        public int vtableOffset;
        public int flags;
    }

    public static final class EntityDef {
        public long id;
        public long uid;
        public String name;
        public final List<PropertyDef> properties = new ArrayList<>();
    }

    public static final class FieldValue {
        public final ValueType type;
        public final Object value;

        FieldValue(ValueType type, Object value) {
            this.type = type;
            this.value = value;
        }

        public static FieldValue of(Object value) {
            if (value == null) return new FieldValue(ValueType.NULL, null);
            if (value instanceof Boolean) return new FieldValue(ValueType.BOOLEAN, value);
            if (value instanceof Integer || value instanceof Short || value instanceof Byte || value instanceof Character) {
                return new FieldValue(ValueType.INTEGER, ((Number) value).intValue());
            }
            if (value instanceof Long) return new FieldValue(ValueType.LONG, value);
            if (value instanceof Float) return new FieldValue(ValueType.FLOAT, value);
            if (value instanceof Double) return new FieldValue(ValueType.DOUBLE, value);
            if (value instanceof String) return new FieldValue(ValueType.STRING, value);
            if (value instanceof byte[]) return new FieldValue(ValueType.BYTE_VECTOR, value);
            return new FieldValue(ValueType.STRING, String.valueOf(value));
        }
    }

    public static final class RelationRow {
        public final int relationId;
        public final boolean inverse;
        public final long sourceId;
        public final long targetId;

        public RelationRow(int relationId, boolean inverse, long sourceId, long targetId) {
            this.relationId = relationId;
            this.inverse = inverse;
            this.sourceId = sourceId;
            this.targetId = targetId;
        }
    }

    public static final class Database {
        public final Map<String, List<Map<String, FieldValue>>> records;
        public final List<RelationRow> relations;

        public Database(Map<String, List<Map<String, FieldValue>>> records, List<RelationRow> relations) {
            this.records = records;
            this.relations = relations;
        }
    }

    private XiaoxingObjectBoxReader() {
    }

    public static Map<String, List<Map<String, FieldValue>>> read(byte[] lmdbBytes) throws Exception {
        return readAll(lmdbBytes).records;
    }

    public static Database readAll(byte[] lmdbBytes) throws Exception {
        List<XiaoxingLmdbReader.Entry> entries = XiaoxingLmdbReader.read(lmdbBytes);
        Map<Long, EntityDef> schema = readModel(entries);
        if (schema.isEmpty()) {
            throw new IllegalArgumentException("ObjectBox 模型元数据为空");
        }

        Map<String, List<Map<String, FieldValue>>> records = new LinkedHashMap<>();
        for (EntityDef entity : schema.values()) {
            records.put(entity.name, new ArrayList<>());
        }
        List<RelationRow> relations = new ArrayList<>();

        for (XiaoxingLmdbReader.Entry entry : entries) {
            if (entry.key.length == 12) {
                long prefix = readU32BE(entry.key, 0);
                if ((prefix & 0xFF000000L) == 0x08000000L) {
                    int relationId = (int) ((prefix & 0x00FFFFFFL) >>> 2);
                    boolean inverse = (prefix & 2L) != 0;
                    long sourceId = readU32BE(entry.key, 4);
                    long targetId = readU32BE(entry.key, 8);
                    relations.add(new RelationRow(relationId, inverse, sourceId, targetId));
                }
                continue;
            }
            if (entry.key.length != 8) continue;
            long prefix = readU32BE(entry.key, 0);
            if ((prefix & 0xFF000000L) != 0x18000000L || (prefix % 4L) != 0L) continue;
            long entityId = (prefix - 0x18000000L) / 4L;
            EntityDef entity = schema.get(entityId);
            if (entity == null) {
                throw new IllegalArgumentException("发现未知 ObjectBox 实体 ID: " + entityId);
            }
            long objectId = readU32BE(entry.key, 4);
            Map<String, FieldValue> row = decodeRow(entry.value, entity);
            FieldValue idValue = row.get("id");
            long rowId = idValue == null ? -1L : asLong(idValue);
            if (rowId != objectId) {
                throw new IllegalArgumentException("ObjectBox 记录 ID 不一致: "
                        + entity.name + " key=" + objectId + " row=" + rowId);
            }
            records.computeIfAbsent(entity.name, k -> new ArrayList<>()).add(row);
        }
        return new Database(records, relations);
    }

    private static Map<Long, EntityDef> readModel(List<XiaoxingLmdbReader.Entry> entries) {
        Map<Long, EntityDef> schema = new HashMap<>();
        for (XiaoxingLmdbReader.Entry entry : entries) {
            if (entry.key.length != 8) continue;
            if (entry.key[0] != 0 || entry.key[1] != 0 || entry.key[2] != 0 || entry.key[3] != 0) continue;
            long modelKey = readU64BE(entry.key, 0);
            if (modelKey == 0L) continue;

            Table table = new Table(entry.value);
            long entityId = table.scalarInt(1, 0) & 0xFFFFFFFFL;
            if (entityId != modelKey) {
                throw new IllegalArgumentException("ObjectBox 实体元数据 ID 不一致: key="
                        + modelKey + " meta=" + entityId);
            }
            EntityDef entity = new EntityDef();
            entity.id = entityId;
            entity.uid = table.scalarLong(0, 0L);
            entity.name = table.string(3);
            if (entity.name == null || entity.name.isEmpty()) {
                entity.name = "Entity_" + entityId;
            }
            for (Table propTable : table.vector(4)) {
                PropertyDef prop = new PropertyDef();
                prop.uid = propTable.scalarLong(0, 0L);
                prop.id = propTable.scalarInt(1, 0);
                prop.name = propTable.string(6);
                prop.type = propTable.scalarU16(7, 0);
                prop.vtableOffset = propTable.scalarU16(8, 0);
                prop.flags = propTable.scalarInt(9, 0);
                if (prop.name == null || prop.name.isEmpty()) {
                    throw new IllegalArgumentException("ObjectBox 字段缺少名称: entity=" + entity.name);
                }
                entity.properties.add(prop);
            }
            schema.put(entityId, entity);
        }
        return schema;
    }

    private static Map<String, FieldValue> decodeRow(byte[] value, EntityDef entity) {
        Table table = new Table(value);
        Map<String, FieldValue> row = new LinkedHashMap<>();
        for (PropertyDef prop : entity.properties) {
            if (prop.vtableOffset < 4 || (prop.vtableOffset % 2) != 0) {
                throw new IllegalArgumentException("非法字段偏移: " + entity.name + "." + prop.name);
            }
            int slot = (prop.vtableOffset - 4) / 2;
            Object val;
            switch (prop.type) {
                case 1:
                    val = table.scalarBool(slot, false);
                    break;
                case 2:
                    val = (int) table.scalarByte(slot, (byte) 0);
                    break;
                case 3:
                    val = (int) table.scalarShort(slot, (short) 0);
                    break;
                case 4:
                    val = table.scalarU16(slot, 0);
                    break;
                case 5:
                    val = table.scalarInt(slot, 0);
                    break;
                case 6:
                case 10:
                    val = table.scalarLong(slot, 0L);
                    break;
                case 7:
                    val = table.scalarFloat(slot, 0f);
                    break;
                case 8:
                    val = table.scalarDouble(slot, 0d);
                    break;
                case 9:
                    val = table.string(slot);
                    break;
                case 11:
                    val = table.scalarLong(slot, 0L);
                    break;
                case 12:
                    throw new IllegalArgumentException("暂不支持 ObjectBox DateNano 字段: "
                            + entity.name + "." + prop.name);
                case 23:
                    val = table.byteVector(slot);
                    break;
                default:
                    throw new IllegalArgumentException("不支持的 ObjectBox 字段类型 " + prop.type
                            + ": " + entity.name + "." + prop.name);
            }
            row.put(prop.name, FieldValue.of(val));
        }
        return row;
    }

    public static boolean asBool(Map<String, FieldValue> row, String key) {
        FieldValue v = row.get(key);
        if (v == null || v.value == null) return false;
        if (v.value instanceof Boolean) return (Boolean) v.value;
        if (v.value instanceof Number) return ((Number) v.value).intValue() != 0;
        return false;
    }

    public static int asInt(Map<String, FieldValue> row, String key) {
        FieldValue v = row.get(key);
        if (v == null || v.value == null) return 0;
        if (v.value instanceof Number) return ((Number) v.value).intValue();
        return 0;
    }

    public static long asLong(Map<String, FieldValue> row, String key) {
        FieldValue v = row.get(key);
        if (v == null) return 0L;
        return asLong(v);
    }

    public static long asLong(FieldValue v) {
        if (v == null || v.value == null) return 0L;
        if (v.value instanceof Number) return ((Number) v.value).longValue();
        return 0L;
    }

    public static double asDouble(Map<String, FieldValue> row, String key) {
        FieldValue v = row.get(key);
        if (v == null || v.value == null) return 0.0;
        if (v.value instanceof Number) return ((Number) v.value).doubleValue();
        return 0.0;
    }

    public static String asString(Map<String, FieldValue> row, String key) {
        FieldValue v = row.get(key);
        if (v == null || v.value == null) return null;
        return String.valueOf(v.value);
    }

    private static long readU32BE(byte[] data, int offset) {
        return ((data[offset] & 0xFFL) << 24)
                | ((data[offset + 1] & 0xFFL) << 16)
                | ((data[offset + 2] & 0xFFL) << 8)
                | (data[offset + 3] & 0xFFL);
    }

    private static long readU64BE(byte[] data, int offset) {
        return (readU32BE(data, offset) << 32) | readU32BE(data, offset + 4);
    }

    private static final class Table {
        private final byte[] data;
        private final int pos;
        private final int vt;
        private final int vsize;

        Table(byte[] data) {
            this(data, readU32(data, 0));
        }

        Table(byte[] data, int pos) {
            this.data = data;
            this.pos = pos;
            if (pos < 0 || pos + 4 > data.length) {
                throw new IllegalArgumentException("FlatBuffer 表位置越界");
            }
            int vtRel = readInt(data, pos);
            this.vt = pos - vtRel;
            if (this.vt < 0 || this.vt + 4 > data.length) {
                throw new IllegalArgumentException("FlatBuffer vtable 越界");
            }
            this.vsize = readU16(data, this.vt);
            if (this.vsize < 4 || this.vt + this.vsize > data.length) {
                throw new IllegalArgumentException("FlatBuffer vtable 无效");
            }
        }

        private Integer fieldOffset(int slot) {
            int entry = 4 + slot * 2;
            if (entry + 2 > this.vsize) return null;
            int off = readU16(this.data, this.vt + entry);
            if (off == 0) return null;
            int p = this.pos + off;
            if (p < 0 || p + 1 > this.data.length) {
                throw new IllegalArgumentException("FlatBuffer 字段位置越界");
            }
            return p;
        }

        private int indirect(int p) {
            return p + readInt(this.data, p);
        }

        String string(int slot) {
            Integer p = fieldOffset(slot);
            if (p == null) return null;
            int s = indirect(p);
            int len = readU32(this.data, s);
            if (len < 0 || (long) s + 4 + len > this.data.length) {
                throw new IllegalArgumentException("FlatBuffer 字符串越界");
            }
            return new String(this.data, s + 4, len, StandardCharsets.UTF_8);
        }

        byte[] byteVector(int slot) {
            Integer p = fieldOffset(slot);
            if (p == null) return null;
            int s = indirect(p);
            int len = readU32(this.data, s);
            if (len < 0 || (long) s + 4 + len > this.data.length) {
                throw new IllegalArgumentException("FlatBuffer 字节向量越界");
            }
            byte[] out = new byte[len];
            System.arraycopy(this.data, s + 4, out, 0, len);
            return out;
        }

        List<Table> vector(int slot) {
            Integer p = fieldOffset(slot);
            if (p == null) return new ArrayList<>();
            int vec = indirect(p);
            int count = readU32(this.data, vec);
            if (count < 0 || (long) vec + 4 + (long) count * 4L > this.data.length) {
                throw new IllegalArgumentException("FlatBuffer 向量越界");
            }
            List<Table> out = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                int elem = vec + 4 + i * 4;
                int tablePos = indirect(elem);
                out.add(new Table(this.data, tablePos));
            }
            return out;
        }

        boolean scalarBool(int slot, boolean def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            if (p + 1 > this.data.length) throw new IllegalArgumentException("FlatBuffer 读取越界");
            return this.data[p] != 0;
        }

        byte scalarByte(int slot, byte def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            if (p + 1 > this.data.length) throw new IllegalArgumentException("FlatBuffer 读取越界");
            return this.data[p];
        }

        short scalarShort(int slot, short def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            return (short) readU16(this.data, p);
        }

        int scalarU16(int slot, int def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            return readU16(this.data, p);
        }

        int scalarInt(int slot, int def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            return readInt(this.data, p);
        }

        long scalarLong(int slot, long def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            return readLong(this.data, p);
        }

        float scalarFloat(int slot, float def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            int bits = readInt(this.data, p);
            return Float.intBitsToFloat(bits);
        }

        double scalarDouble(int slot, double def) {
            Integer p = fieldOffset(slot);
            if (p == null) return def;
            return Double.longBitsToDouble(readLong(this.data, p));
        }
    }

    private static int readU16(byte[] data, int offset) {
        if (offset < 0 || offset + 2 > data.length) {
            throw new IllegalArgumentException("FlatBuffer 读取越界");
        }
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private static int readInt(byte[] data, int offset) {
        if (offset < 0 || offset + 4 > data.length) {
            throw new IllegalArgumentException("FlatBuffer 读取越界");
        }
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static int readU32(byte[] data, int offset) {
        return readInt(data, offset);
    }

    private static long readLong(byte[] data, int offset) {
        if (offset < 0 || offset + 8 > data.length) {
            throw new IllegalArgumentException("FlatBuffer 读取越界");
        }
        return (data[offset] & 0xFFL)
                | ((data[offset + 1] & 0xFFL) << 8)
                | ((data[offset + 2] & 0xFFL) << 16)
                | ((data[offset + 3] & 0xFFL) << 24)
                | ((data[offset + 4] & 0xFFL) << 32)
                | ((data[offset + 5] & 0xFFL) << 40)
                | ((data[offset + 6] & 0xFFL) << 48)
                | ((data[offset + 7] & 0xFFL) << 56);
    }
}
