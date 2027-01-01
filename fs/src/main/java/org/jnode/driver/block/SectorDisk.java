/*
 * Copyright (c) 2022 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package org.jnode.driver.block;

import java.io.IOException;
import java.nio.ByteBuffer;


/**
 * A {@link VirtualDisk} for NOT solid disk images.
 * <p>
 * Images like "d88" hold extra information between sectors, so a position on the disk
 * can not be converted to a position in the image by adding a header size.
 * An implementation only has to provide {@link #readSector(long, ByteBuffer)},
 * this interface converts byte positions jnode uses into logical sector numbers.
 * </p>
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2022-11-01 nsano initial version <br>
 */
public interface SectorDisk extends VirtualDisk {

    /**
     * Read whole one sector.
     *
     * @param lba logical sector number, 0 origin
     * @param dest has {@link #getSectorSize()} bytes remaining, will be filled up
     * @throws IOException when the sector does not exist
     */
    void readSector(long lba, ByteBuffer dest) throws IOException;

    @Override
    default void read(long offset, ByteBuffer dest) throws IOException {
        int sectorSize = getSectorSize();
        ByteBuffer sector = ByteBuffer.allocate(sectorSize);
        while (dest.hasRemaining()) {
            sector.clear();
            readSector(offset / sectorSize, sector);

            int start = (int) (offset % sectorSize);
            int length = Math.min(sectorSize - start, dest.remaining());
            dest.put(sector.array(), start, length);
            offset += length;
        }
    }
}
