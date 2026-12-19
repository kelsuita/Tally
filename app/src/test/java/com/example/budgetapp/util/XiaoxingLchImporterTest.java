package com.example.budgetapp.util;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.EncryptionMethod;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public class XiaoxingLchImporterTest {

    @Test
    public void decryptsAesZipBackupAndValidatesLmdbMagic() throws Exception {
        byte[] lmdb = new byte[4096];
        lmdb[16] = (byte) 0xDE;
        lmdb[17] = (byte) 0xC0;
        lmdb[18] = (byte) 0xEF;
        lmdb[19] = (byte) 0xBE;
        lmdb[100] = 42;

        byte[] lch = buildEncryptedZip("v4.0.8_db2", lmdb, XiaoxingLchImporter.DEFAULT_PASSWORD);
        byte[] decrypted = XiaoxingLchImporter.decryptToLmdbBytes(lch, XiaoxingLchImporter.DEFAULT_PASSWORD);
        assertArrayEquals(lmdb, decrypted);
    }

    @Test
    public void rejectsWrongPasswordWithFriendlyError() throws Exception {
        byte[] lmdb = new byte[4096];
        lmdb[16] = (byte) 0xDE;
        lmdb[17] = (byte) 0xC0;
        lmdb[18] = (byte) 0xEF;
        lmdb[19] = (byte) 0xBE;
        byte[] lch = buildEncryptedZip("v4.0.8_db2", lmdb, XiaoxingLchImporter.DEFAULT_PASSWORD);

        try {
            XiaoxingLchImporter.decryptToLmdbBytes(lch, "wrong-password");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
            assertTrue(expected.getMessage().contains("解密失败"));
        }
    }

    @Test
    public void rejectsEmptyFile() {
        try {
            XiaoxingLchImporter.decryptToLmdbBytes(new byte[0], XiaoxingLchImporter.DEFAULT_PASSWORD);
            fail("expected IllegalArgumentException");
        } catch (Exception expected) {
            assertTrue(expected.getMessage().contains("为空"));
        }
    }

    @Test
    public void rejectsNonLmdbDatabase() throws Exception {
        byte[] notLmdb = "not an LMDB database".getBytes(StandardCharsets.UTF_8);
        byte[] lch = buildEncryptedZip("v4.0.8_db2", notLmdb, XiaoxingLchImporter.DEFAULT_PASSWORD);
        try {
            XiaoxingLchImporter.decryptToLmdbBytes(lch, XiaoxingLchImporter.DEFAULT_PASSWORD);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private static byte[] buildEncryptedZip(String entryName, byte[] content, String password) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(out, password.toCharArray())) {
            ZipParameters params = new ZipParameters();
            params.setFileNameInZip(entryName);
            params.setEncryptFiles(true);
            params.setEncryptionMethod(EncryptionMethod.AES);
            params.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
            zos.putNextEntry(params);
            zos.write(content);
            zos.closeEntry();
        }
        return out.toByteArray();
    }
}
