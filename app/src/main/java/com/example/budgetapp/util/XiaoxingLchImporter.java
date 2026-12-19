package com.example.budgetapp.util;

import com.example.budgetapp.BackupData;
import com.example.budgetapp.database.AssetAccount;

import net.lingala.zip4j.io.inputstream.ZipInputStream;
import net.lingala.zip4j.model.LocalFileHeader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 小星记账完整加密备份（.lch）导入入口。
 *
 * .lch 为 WinZip AES-256 加密的 ZIP，内部唯一成员为 ObjectBox/LMDB 数据库快照。
 * 当前验证密码适用于小星 4.0.8（v4.0.8_db2）。
 */
public final class XiaoxingLchImporter {

    public static final String DEFAULT_PASSWORD = "EuIDl^FFs29x1sw@";
    private static final int MAX_DATABASE_BYTES = 128 * 1024 * 1024;

    private XiaoxingLchImporter() {
    }

    public static BackupData importFromLch(
            byte[] lchBytes,
            List<String> expenseCategories,
            List<String> incomeCategories,
            Map<String, List<String>> subCategoryMap,
            List<AssetAccount> existingAssets
    ) throws Exception {
        byte[] database = decryptToLmdbBytes(lchBytes, DEFAULT_PASSWORD);
        return XiaoxingBackupImportParser.parse(
                database, expenseCategories, incomeCategories, subCategoryMap, existingAssets
        );
    }

    public static byte[] decryptToLmdbBytes(byte[] lchBytes, String password) throws Exception {
        if (lchBytes == null || lchBytes.length < 4) {
            throw new IllegalArgumentException("小星备份文件为空");
        }
        char[] pwd = (password == null ? DEFAULT_PASSWORD : password).toCharArray();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(lchBytes), pwd)) {
            LocalFileHeader header;
            byte[] fallback = null;
            while ((header = zis.getNextEntry()) != null) {
                if (header.isDirectory()) continue;
                String name = header.getFileName() == null ? "" : header.getFileName();
                byte[] content = readEntry(zis);
                if (name.toLowerCase(Locale.ROOT).endsWith("_db2")) {
                    validateDatabase(content);
                    return content;
                }
                if (fallback == null && content.length > 0) {
                    fallback = content;
                }
            }
            if (fallback != null) {
                validateDatabase(fallback);
                return fallback;
            }
            throw new IllegalArgumentException("小星备份文件中未找到数据库成员");
        } catch (IOException | RuntimeException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
            if (msg.contains("password") || msg.contains("mac") || msg.contains("encrypt")
                    || msg.contains("wrong") || msg.contains("invalid")) {
                throw new IllegalArgumentException(
                        "小星备份解密失败：密码不匹配或文件损坏（当前仅验证支持小星 4.0.8 备份）", e
                );
            }
            throw e;
        }
    }

    private static byte[] readEntry(ZipInputStream zis) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int read;
        while ((read = zis.read(buffer)) != -1) {
            out.write(buffer, 0, read);
            if (out.size() > MAX_DATABASE_BYTES) {
                throw new IllegalArgumentException("小星备份解压后的数据库过大，已终止导入");
            }
        }
        return out.toByteArray();
    }

    private static void validateDatabase(byte[] data) {
        if (data == null || data.length < 4096) {
            throw new IllegalArgumentException("解密后的小星数据库文件过短");
        }
        int magic = (data[16] & 0xFF)
                | ((data[17] & 0xFF) << 8)
                | ((data[18] & 0xFF) << 16)
                | ((data[19] & 0xFF) << 24);
        if ((magic & 0xFFFFFFFFL) != 0xBEEFC0DEL) {
            throw new IllegalArgumentException("解密后的文件不是有效的小星 ObjectBox 数据库（仅验证支持 4.0.8）");
        }
    }
}
