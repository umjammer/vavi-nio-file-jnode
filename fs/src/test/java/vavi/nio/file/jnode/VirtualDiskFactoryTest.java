/*
 * Copyright (c) 2027 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.nio.file.jnode;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.jnode.driver.block.SectorDisk;
import org.jnode.driver.block.VirtualDisk;
import org.jnode.driver.block.VirtualDiskDevice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;


/**
 * VirtualDiskFactoryTest.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2027-01-01 nsano initial version <br>
 */
class VirtualDiskFactoryTest {

    static final int CYLINDERS = 40, HEADS = 2, SECTORS = 16, BPS = 256;
    static final int TOTAL = CYLINDERS * HEADS * SECTORS;
    static final int D88_HEADER = 688, D88_SECTOR_HEADER = 16;

    @TempDir
    Path dir;

    /** contents as a disk, every sector is different from others */
    static byte[] contents() {
        ByteBuffer bb = ByteBuffer.allocate(TOTAL * BPS);
        for (int i = 0; i < bb.capacity() / 4; i++) {
            bb.putInt(i);
        }
        return bb.array();
    }

    /** @param missing logical sector number which is not recorded, should be the last of a track, -1: none */
    Path createD88(byte[] contents, int missing) throws IOException {
        int size = D88_HEADER + TOTAL * (D88_SECTOR_HEADER + BPS) - (missing >= 0 ? D88_SECTOR_HEADER + BPS : 0);
        ByteBuffer bb = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(28, size);
        bb.position(D88_HEADER);
        for (int lba = 0; lba < TOTAL; lba++) {
            int track = lba / SECTORS;
            if (lba % SECTORS == 0) {
                bb.putInt(32 + track * 4, bb.position());
            }
            if (lba == missing) {
                continue;
            }
            int sectors = missing / SECTORS == track && missing >= 0 ? SECTORS - 1 : SECTORS;
            bb.put((byte) (track / HEADS)).put((byte) (track % HEADS)).put((byte) (lba % SECTORS + 1)).put((byte) 1); // C, H, R, N
            bb.putShort((short) sectors).put(new byte[8]).putShort((short) BPS);
            bb.put(contents, lba * BPS, BPS);
        }
        return Files.write(dir.resolve("test.d88"), bb.array());
    }

    static byte[] read(VirtualDiskDevice device, long offset, int length) throws IOException {
        ByteBuffer bb = ByteBuffer.allocate(length);
        device.read(offset, bb);
        assertFalse(bb.hasRemaining());
        return bb.array();
    }

    @Test
    @DisplayName("not solid disk is read as if it were solid")
    void d88() throws Exception {
        byte[] contents = contents();
        VirtualDisk disk = VirtualDiskFactory.getInstance().createVirtualDiskFactory(createD88(contents, -1));
        assertInstanceOf(SectorDisk.class, disk);
        assertEquals(BPS, disk.getSectorSize());
        assertEquals(contents.length, disk.getLength());

        VirtualDiskDevice device = new VirtualDiskDevice(disk);
        // whole, over sectors, tracks, heads and cylinders
        assertArrayEquals(contents, read(device, 0, contents.length));
        // not aligned, over a track
        int offset = SECTORS * BPS - 100;
        assertArrayEquals(Arrays.copyOfRange(contents, offset, offset + 1000), read(device, offset, 1000));
        // with an offset of a partition
        device.addOffset(3 * SECTORS * BPS);
        assertArrayEquals(Arrays.copyOfRange(contents, 3 * SECTORS * BPS + 10, 3 * SECTORS * BPS + 20), read(device, 10, 10));
    }

    @Test
    @DisplayName("reading a sector which does not exist is an error")
    void d88Missing() throws Exception {
        byte[] contents = contents();
        int missing = TOTAL - 1;
        VirtualDisk disk = VirtualDiskFactory.getInstance().createVirtualDiskFactory(createD88(contents, missing));
        VirtualDiskDevice device = new VirtualDiskDevice(disk);

        int offset = (missing - 1) * BPS;
        assertArrayEquals(Arrays.copyOfRange(contents, offset, offset + BPS), read(device, offset, BPS));
        assertThrows(IOException.class, () -> read(device, offset + 1, BPS));
        assertThrows(IOException.class, () -> read(device, (long) TOTAL * BPS, 1));
    }

    @Test
    @DisplayName("unknown image is treated as a solid disk w/o header")
    void raw() throws Exception {
        byte[] contents = new byte[4096];
        Arrays.fill(contents, 1000, 2000, (byte) 0x5a);
        Path path = Files.write(dir.resolve("test.raw"), contents);
        VirtualDisk disk = VirtualDiskFactory.getInstance().createVirtualDiskFactory(path);
        try {
            assertEquals(512, disk.getSectorSize());
            assertEquals(contents.length, disk.getLength());
            assertArrayEquals(Arrays.copyOfRange(contents, 900, 2100), read(new VirtualDiskDevice(disk), 900, 1200));
        } finally {
            disk.close();
        }
    }
}
