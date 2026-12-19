package com.example.budgetapp.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 极简只读 LMDB 文件解析器，用于读取小星记账 ObjectBox 备份中的静态 data.mdb 快照。
 *
 * 仅支持单文件 LMDB、64 位小端布局、主数据库为普通 B+ 树（branch/leaf/overflow）的场景。
 */
public final class XiaoxingLmdbReader {

    public static final class Entry {
        public final byte[] key;
        public final byte[] value;

        public Entry(byte[] key, byte[] value) {
            this.key = key;
            this.value = value;
        }
    }

    private static final long META_MAGIC = 0xBEEFC0DEL;
    private static final int PAGE_HEADER_SIZE = 16;
    private static final int PAGE_FLAGS_OFFSET = 10;
    private static final int PAGE_LOWER_OFFSET = 12;

    private static final int P_BRANCH = 0x01;
    private static final int P_LEAF = 0x02;
    private static final int P_OVERFLOW = 0x04;
    private static final int P_META = 0x08;
    private static final int P_LEAF2 = 0x20;
    private static final int F_BIGDATA = 0x01;
    private static final int F_SUBDATA = 0x02;
    private static final int F_DUPDATA = 0x04;

    private XiaoxingLmdbReader() {
    }

    public static List<Entry> read(byte[] data) throws Exception {
        if (data == null || data.length < 4096) {
            throw new IllegalArgumentException("LMDB 数据过短或为空");
        }

        int pageSize = detectPageSize(data);
        MetaPage meta = chooseMetaPage(data, pageSize);
        if (meta == null) {
            throw new IllegalArgumentException("未找到有效的 LMDB meta 页");
        }
        if ((meta.dbFlags & 0x04) != 0) { // MDB_DUPSORT
            throw new IllegalArgumentException("暂不支持 DUPSORT 类型的 LMDB 主数据库");
        }
        if (meta.root <= 0) {
            return new ArrayList<>();
        }

        List<Entry> entries = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(meta.root);
        while (!stack.isEmpty()) {
            long pgno = stack.pop();
            if (pgno <= 0 || !visited.add(pgno)) {
                throw new IllegalArgumentException("LMDB B+ 树页号异常或存在循环: " + pgno);
            }
            long pageOffset = Math.multiplyExact(pgno, (long) pageSize);
            if (pageOffset < 0 || pageOffset + pageSize > data.length) {
                throw new IllegalArgumentException("LMDB 页越界: " + pgno);
            }

            int flags = readU16(data, (int) pageOffset + PAGE_FLAGS_OFFSET);
            int lower = readU16(data, (int) pageOffset + PAGE_LOWER_OFFSET);
            if ((flags & P_LEAF2) != 0) {
                throw new IllegalArgumentException("暂不支持 LMDB LEAF2 页");
            }
            boolean isBranch = (flags & P_BRANCH) != 0;
            boolean isLeaf = (flags & P_LEAF) != 0;
            if (!isBranch && !isLeaf) {
                throw new IllegalArgumentException("LMDB 遇到非预期的页类型: " + flags);
            }
            if (lower < PAGE_HEADER_SIZE || lower > pageSize || ((lower - PAGE_HEADER_SIZE) & 1) != 0) {
                throw new IllegalArgumentException("LMDB 页指针区异常: " + lower);
            }
            int numKeys = (lower - PAGE_HEADER_SIZE) / 2;

            if (isBranch) {
                List<Long> children = new ArrayList<>(numKeys);
                for (int i = 0; i < numKeys; i++) {
                    int ptrOff = readU16(data, (int) pageOffset + PAGE_HEADER_SIZE + 2 * i);
                    int nodeOff = (int) pageOffset + ptrOff;
                    validateNode(data, nodeOff, (int) pageOffset, pageSize, false);

                    long lo = readU16(data, nodeOff);
                    long hi = readU16(data, nodeOff + 2);
                    long top = readU16(data, nodeOff + 4);
                    long childPgno = lo | (hi << 16) | (top << 32);
                    children.add(childPgno);
                }
                for (int i = children.size() - 1; i >= 0; i--) {
                    stack.push(children.get(i));
                }
            } else {
                for (int i = 0; i < numKeys; i++) {
                    int ptrOff = readU16(data, (int) pageOffset + PAGE_HEADER_SIZE + 2 * i);
                    int nodeOff = (int) pageOffset + ptrOff;
                    validateNode(data, nodeOff, (int) pageOffset, pageSize, true);

                    int lo = readU16(data, nodeOff);
                    int hi = readU16(data, nodeOff + 2);
                    int nodeFlags = readU16(data, nodeOff + 4);
                    int keySize = readU16(data, nodeOff + 6);
                    long dataSize = ((long) hi << 16) | lo;
                    int keyOff = nodeOff + 8;
                    if (keyOff + keySize > (int) pageOffset + pageSize) {
                        throw new IllegalArgumentException("LMDB key 越界");
                    }
                    byte[] key = Arrays.copyOfRange(data, keyOff, keyOff + keySize);
                    int dataOff = keyOff + keySize;

                    if ((nodeFlags & (F_SUBDATA | F_DUPDATA)) != 0 && (nodeFlags & F_BIGDATA) == 0) {
                        throw new IllegalArgumentException("暂不支持含子库/重复数据的 LMDB 记录");
                    }

                    byte[] value;
                    if ((nodeFlags & F_BIGDATA) != 0) {
                        if (dataOff + 8 > (int) pageOffset + pageSize) {
                            throw new IllegalArgumentException("LMDB overflow 页号越界");
                        }
                        long overflowPgno = readLongLE(data, dataOff);
                        long overflowOff = Math.multiplyExact(overflowPgno, (long) pageSize) + PAGE_HEADER_SIZE;
                        if (overflowPgno <= 0 || dataSize < 0 || overflowOff + dataSize > data.length) {
                            throw new IllegalArgumentException("LMDB overflow 数据越界");
                        }
                        value = Arrays.copyOfRange(data, (int) overflowOff, (int) (overflowOff + dataSize));
                    } else {
                        if (dataSize > Integer.MAX_VALUE || dataOff + dataSize > (int) pageOffset + pageSize) {
                            throw new IllegalArgumentException("LMDB value 越界");
                        }
                        value = Arrays.copyOfRange(data, dataOff, dataOff + (int) dataSize);
                    }
                    entries.add(new Entry(key, value));
                }
            }
        }
        return entries;
    }

    private static void validateNode(
            byte[] data,
            int nodeOff,
            int pageOffset,
            int pageSize,
            boolean leaf
    ) {
        if (nodeOff < pageOffset + PAGE_HEADER_SIZE || nodeOff + 8 > pageOffset + pageSize) {
            throw new IllegalArgumentException("LMDB node 偏移越界");
        }
        int keySize = readU16(data, nodeOff + 6);
        int nodeFlags = readU16(data, nodeOff + 4);
        long inlineDataSize = 0L;
        if (leaf) {
            if ((nodeFlags & F_BIGDATA) != 0) {
                inlineDataSize = 8L;
            } else {
                int lo = readU16(data, nodeOff);
                int hi = readU16(data, nodeOff + 2);
                inlineDataSize = ((long) hi << 16) | lo;
            }
        }
        long end = (long) nodeOff + 8 + keySize + inlineDataSize;
        if (end > (long) pageOffset + pageSize) {
            throw new IllegalArgumentException("LMDB node 内容越界");
        }
    }

    private static int detectPageSize(byte[] data) {
        int stored = readIntLE(data, 40);
        if (isValidPageSize(stored) && hasMetaMagic(data, 0) && hasMetaMagic(data, stored)) {
            return stored;
        }
        int[] candidates = {4096, 8192, 16384, 32768, 65536, 2048, 1024, 512};
        for (int candidate : candidates) {
            if (data.length >= candidate + 20 && hasMetaMagic(data, 0) && hasMetaMagic(data, candidate)) {
                int alsoStored = readIntLE(data, 40);
                if (isValidPageSize(alsoStored) && alsoStored == candidate) {
                    return candidate;
                }
            }
        }
        if (isValidPageSize(stored) && hasMetaMagic(data, 0)) {
            return stored;
        }
        throw new IllegalArgumentException("无法识别 LMDB 页大小");
    }

    private static boolean isValidPageSize(int size) {
        return size >= 512 && size <= 65536 && (size & (size - 1)) == 0;
    }

    private static boolean hasMetaMagic(byte[] data, int pageOffset) {
        if (pageOffset < 0 || pageOffset + 20 > data.length) return false;
        if ((readIntLE(data, pageOffset + 16) & 0xFFFFFFFFL) != META_MAGIC) return false;
        int flags = readU16(data, pageOffset + 10);
        return (flags & P_META) != 0;
    }

    private static final class MetaPage {
        long txnId;
        long root;
        int dbFlags;
    }

    private static MetaPage chooseMetaPage(byte[] data, int pageSize) {
        MetaPage best = null;
        for (int i = 0; i < 2; i++) {
            int offset = i * pageSize;
            if (!hasMetaMagic(data, offset)) continue;
            int version = readIntLE(data, offset + 20);
            if (version != 1) continue;
            long txnId = readLongLE(data, offset + 144);
            long root = readLongLE(data, offset + 128);
            long lastPg = readLongLE(data, offset + 136);
            int dbFlags = readU16(data, offset + 92);
            if (lastPg <= 0 || root < 0) continue;
            if (best == null || txnId > best.txnId) {
                MetaPage meta = new MetaPage();
                meta.txnId = txnId;
                meta.root = root;
                meta.dbFlags = dbFlags;
                best = meta;
            }
        }
        return best;
    }

    private static int readU16(byte[] data, int offset) {
        if (offset < 0 || offset + 2 > data.length) {
            throw new IllegalArgumentException("LMDB 读取越界: " + offset);
        }
        return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
    }

    private static int readIntLE(byte[] data, int offset) {
        if (offset < 0 || offset + 4 > data.length) {
            throw new IllegalArgumentException("LMDB 读取越界: " + offset);
        }
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static long readLongLE(byte[] data, int offset) {
        if (offset < 0 || offset + 8 > data.length) {
            throw new IllegalArgumentException("LMDB 读取越界: " + offset);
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
