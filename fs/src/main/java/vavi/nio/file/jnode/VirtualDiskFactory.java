/*
 * Copyright (c) 2022 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.nio.file.jnode;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;

import org.jnode.driver.block.VirtualDisk;
import org.jnode.fs.emu.EmuSectorDisk;
import vavi.emu.disk.Disk;
import vavi.emu.disk.LogicalDisk;

import static java.lang.System.getLogger;


/**
 * VirtualDiskFactory.
 * <p>
 * virtual disk detector using "vavi-nio-file-emu".
 * </p>
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (umjammer)
 * @version 0.00 2022/02/12 umjammer initial version <br>
 */
public class VirtualDiskFactory {

    private static final Logger logger = getLogger(VirtualDiskFactory.class.getName());

    /** file name encoding of "vavi-nio-file-emu" (read once at its class loading) */
    private static final String EMU_ENCODING_KEY = "vavix.io.fat.FileEntry.encoding";

    static {
        // file names on emu disks are japanese same as org.jnode.fs.pc98.PC98FileSystemType
        if (System.getProperty(EMU_ENCODING_KEY) == null) {
            System.setProperty(EMU_ENCODING_KEY, System.getProperty("org.jnode.file.encoding", "MS932"));
        }
    }

    private VirtualDiskFactory() {}

    /** */
    private static final VirtualDiskFactory instance = new VirtualDiskFactory();

    /** */
    public static VirtualDiskFactory getInstance() {
        return instance;
    }

    /**
     * <ul>
     *  <li>[header] + solid image ... {@link SolidDisk}</li>
     *  <li>image that has other info among disk data (e.g. "d88") ... {@link EmuSectorDisk}</li>
     *  <li>unknown ... {@link SolidDisk} w/o header, jnode will detect contents</li>
     * </ul>
     */
    public VirtualDisk createVirtualDiskFactory(Path path) throws IOException {
        Disk disk;
        try {
            disk = Disk.read(path);
        } catch (IllegalArgumentException e) { // not found for disk
logger.log(Level.DEBUG, "raw disk?: " + e);
            return new SolidDisk(Files.newByteChannel(path), 0, Files.size(path), 512, 0, 0);
        }
logger.log(Level.DEBUG, "disk: " + disk.getClass().getSimpleName() + ", bps: " + disk.getSectorSize() + ", offset: " + disk.getOffset());

        if (isSolid(disk)) {
            return new SolidDisk(Files.newByteChannel(path), disk.getOffset(), disk.getLength(),
                    disk.getSectorSize(), disk.getGeometry().heads, disk.getGeometry().sectors);
        } else {
            LogicalDisk logicalDisk = readLogicalDisk(path, disk);
            return new EmuSectorDisk(disk, logicalDisk);
        }
    }

    /** the sector size is unknown until sectors are read == each sector has own info == not solid */
    private static boolean isSolid(Disk disk) {
        return disk.getSectorSize() != -1;
    }

    /**
     * loads sectors into the disk also.
     * @return null when not found
     */
    private static LogicalDisk readLogicalDisk(Path path, Disk disk) throws IOException {
        try {
            LogicalDisk logicalDisk = LogicalDisk.read(path, disk);
logger.log(Level.DEBUG, "logicalDisk: " + logicalDisk.getClass().getSimpleName() + ", bps: " + disk.getSectorSize());
            return logicalDisk;
        } catch (IllegalArgumentException e) {
logger.log(Level.DEBUG, "no logicalDisk: " + e);
            return null;
        }
    }

    /** [header] + solid image (read only) */
    private record SolidDisk(SeekableByteChannel sbc, long headerSize, long getLength,
                             int getSectorSize, int getHeads, int getSectors) implements VirtualDisk {

        @Override
        public void read(long offset, ByteBuffer buffer) throws IOException {
            sbc.position(headerSize + offset);
            sbc.read(buffer);
        }

        @Override
        public void write(long offset, ByteBuffer buffer) throws IOException {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setLength(long length) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void close() throws IOException {
            sbc.close();
        }
    }
}
