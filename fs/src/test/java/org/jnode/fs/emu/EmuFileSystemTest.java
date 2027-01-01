/*
 * Copyright (c) 2027 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package org.jnode.fs.emu;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.util.List;

import org.jnode.driver.block.VirtualDiskDevice;
import org.jnode.fs.FSFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vavi.emu.disk.FileEntry;
import vavi.emu.disk.FolderEntry;
import vavi.emu.disk.LogicalDisk;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;


/**
 * EmuFileSystemTest.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2027-01-01 nsano initial version <br>
 */
class EmuFileSystemTest {

    /** @param contents null: reading is not supported */
    static FSFile file(byte[] contents) throws IOException {
        FileEntry entry = new FileEntry() {
            @Override public boolean isDirectory() { return false; }
            @Override public String getName() { return "test"; }
            @Override public long getSize() { return 5; }
        };
        LogicalDisk logicalDisk = new LogicalDisk() {
            @Override public int weight() { return 0; }
            @Override public void setDiskIO(DiskIO disk) {}
            @Override public void read(SeekableByteChannel sbc) {}
            @Override public String imageDescText() { return null; }
            @Override public FolderEntry getRoot() {
                return new FolderEntry() {
                    @Override public List<FileEntry> entries() { return List.of(entry); }
                    @Override public boolean isDirectory() { return true; }
                    @Override public String getName() { return ""; }
                    @Override public long getSize() { return 0; }
                };
            }
            @Override public InputStream getInputStream(FileEntry e) {
                return contents == null ? null : new ByteArrayInputStream(contents);
            }
        };
        EmuFileSystem fs = new EmuFileSystem(new VirtualDiskDevice(null), logicalDisk, true);
        return fs.getRootEntry().getDirectory().getEntry("test").getFile();
    }

    @Test
    @DisplayName("random access")
    void read() throws Exception {
        FSFile file = file(new byte[] {1, 2, 3, 4, 5});
        byte[] b = new byte[2];
        file.read(3, ByteBuffer.wrap(b));
        assertArrayEquals(new byte[] {4, 5}, b);
        file.read(0, ByteBuffer.wrap(b));
        assertArrayEquals(new byte[] {1, 2}, b);
    }

    @Test
    @DisplayName("never returns contents which are not read actually")
    void errors() throws Exception {
        assertThrows(IOException.class, () -> file(new byte[3]).read(0, ByteBuffer.allocate(5)));
        assertThrows(IOException.class, () -> file(null).read(0, ByteBuffer.allocate(5)));
    }
}
