/*
 * Copyright (c) 2025 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package org.jnode.fs.emu;

import org.jnode.driver.Device;
import org.jnode.driver.block.FSBlockDeviceAPI;
import org.jnode.driver.block.VirtualDiskDevice;
import org.jnode.fs.BlockDeviceFileSystemType;
import org.jnode.fs.FileSystemException;
import org.jnode.fs.FileSystemType;
import org.jnode.partitions.PartitionTableEntry;
import vavi.emu.disk.LogicalDisk;


/**
 * EmuFileSystemType.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2025-12-05 nsano initial version <br>
 */
public class EmuFileSystemType implements BlockDeviceFileSystemType<EmuFileSystem>, FileSystemType<EmuFileSystem> {

    @Override
    public String getName() {
        return "EMU";
    }

    @Override
    public String getScheme() {
        return "emu";
    }

    @Override
    public EmuFileSystem create(Device device, boolean readOnly) throws FileSystemException {
        LogicalDisk logicalDisk = getLogicalDisk(device);
        if (logicalDisk == null) {
            throw new FileSystemException("no emu file system is found");
        }
        return new EmuFileSystem(device, logicalDisk, readOnly);
    }

    @Override
    public boolean supports(PartitionTableEntry pte, byte[] firstSector, FSBlockDeviceAPI devApi) {
        return getLogicalDisk(devApi) != null;
    }

    /** @return null when the device is not a disk vavi-nio-file-emu knows the file system on */
    private static LogicalDisk getLogicalDisk(Object device) {
        return device instanceof VirtualDiskDevice vdd && vdd.getVirtualDisk() instanceof EmuSectorDisk disk ?
                disk.getLogicalDisk() : null;
    }
}
