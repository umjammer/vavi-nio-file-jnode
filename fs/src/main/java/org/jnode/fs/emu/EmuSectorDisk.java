/*
 * Copyright (c) 2027 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package org.jnode.fs.emu;

import java.io.IOException;
import java.nio.ByteBuffer;

import org.jnode.driver.block.CHS;
import org.jnode.driver.block.Geometry;
import org.jnode.driver.block.GeometryException;
import org.jnode.driver.block.SectorDisk;
import vavi.emu.disk.Disk;
import vavi.emu.disk.LogicalDisk;
import vavi.emu.disk.Sector;


/**
 * A disk whose sectors are located by "vavi-nio-file-emu" using CHS. (read only)
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2027-01-01 nsano initial version <br>
 */
public class EmuSectorDisk implements SectorDisk {

    private final Disk disk;
    private final LogicalDisk logicalDisk;
    private final Geometry geometry;

    /**
     * @param disk sectors must be loaded already, see {@link Disk#postRead}
     * @param logicalDisk nullable, the file system vavi-nio-file-emu detected
     */
    public EmuSectorDisk(Disk disk, LogicalDisk logicalDisk) {
        this.disk = disk;
        this.logicalDisk = logicalDisk;
        vavi.emu.disk.Geometry g = disk.getGeometry();
        this.geometry = new Geometry(g.cylinders, g.heads, g.sectors);
    }

    /** @return null when vavi-nio-file-emu does not know the file system on this disk */
    public LogicalDisk getLogicalDisk() {
        return logicalDisk;
    }

    @Override
    public void readSector(long lba, ByteBuffer dest) throws IOException {
        if (lba < 0 || lba >= geometry.getTotalSectors()) {
            throw new IOException("sector is out of the disk: " + lba + "/" + geometry.getTotalSectors());
        }
        CHS chs;
        try {
            chs = geometry.getCHS(lba);
        } catch (GeometryException e) {
            throw new IOException(e);
        }
        Sector sector = disk.getSector(chs.getHead(), chs.getCylinder(), chs.getSector() - 1);
        if (sector.notPresent || sector.data == null) {
            throw new IOException("no such sector: " + lba + ", c/h/s: " + chs);
        }
        // a track may have smaller sectors than others, the rest is filled by zero
        int length = Math.min(sector.data.length, dest.remaining());
        dest.put(sector.data, 0, length);
        dest.put(new byte[dest.remaining()]);
    }

    @Override
    public int getSectorSize() {
        return disk.getSectorSize();
    }

    @Override
    public int getSectors() {
        return geometry.getSectors();
    }

    @Override
    public int getHeads() {
        return geometry.getHeads();
    }

    /** the length as a disk, not as an image file */
    @Override
    public long getLength() {
        return geometry.getTotalSectors() * getSectorSize();
    }

    @Override
    public void setLength(long length) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void write(long offset, ByteBuffer buffer) throws IOException {
        throw new UnsupportedOperationException();
    }

    @Override
    public void close() throws IOException {
        // all sectors are on memory
    }
}
