package site.hackery.paramorphism.util.zip;

import java.nio.file.attribute.FileTime;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class ZipEntry implements ZipConstants, Cloneable {
    public static final int STORED = 0;
    public static final int DEFLATED = 8;
    static final long DOS_TIME_BEFORE_1980 = (1L << 21) | (1L << 16);
    private static final long UPPER_DOS_TIME_BOUND = 4036608000000L;

    String name;
    long extendedDosTime = -1L;
    FileTime modifiedTime;
    FileTime accessTime;
    FileTime creationTime;
    long crc = -1L;
    long size = -1L;
    long compressedSize = -1L;
    int method = -1;
    int flags = 0;
    byte[] extra;
    String comment;

    public ZipEntry(String name) {
        Objects.requireNonNull(name, "name");
        if (name.length() > 0xFFFF) {
            throw new IllegalArgumentException("entry name too long");
        }
        this.name = name;
    }

    public ZipEntry(ZipEntry entry) {
        Objects.requireNonNull(entry, "entry");
        this.name = entry.name;
        this.extendedDosTime = entry.extendedDosTime;
        this.modifiedTime = entry.modifiedTime;
        this.accessTime = entry.accessTime;
        this.creationTime = entry.creationTime;
        this.crc = entry.crc;
        this.size = entry.size;
        this.compressedSize = entry.compressedSize;
        this.method = entry.method;
        this.flags = entry.flags;
        this.extra = entry.extra;
        this.comment = entry.comment;
    }

    ZipEntry() {
    }

    public String getName() {
        return this.name;
    }

    public void setTime(long time) {
        this.extendedDosTime = ZipUtils.javaToExtendedDosTime(time);
        if (this.extendedDosTime != DOS_TIME_BEFORE_1980 && time <= UPPER_DOS_TIME_BOUND) {
            this.modifiedTime = null;
        } else {
            this.modifiedTime = FileTime.from(time, TimeUnit.MILLISECONDS);
        }
    }

    public long getTime() {
        if (this.modifiedTime != null) {
            return this.modifiedTime.toMillis();
        }
        return this.extendedDosTime != -1L ? ZipUtils.extendedDosToJavaTime(this.extendedDosTime) : -1L;
    }

    public ZipEntry setLastModifiedTime(FileTime fileTime) {
        this.modifiedTime = Objects.requireNonNull(fileTime, "lastModifiedTime");
        this.extendedDosTime = ZipUtils.javaToExtendedDosTime(fileTime.to(TimeUnit.MILLISECONDS));
        return this;
    }

    public FileTime getLastModifiedTime() {
        if (this.modifiedTime != null) {
            return this.modifiedTime;
        }
        return this.extendedDosTime == -1L ? null : FileTime.from(this.getTime(), TimeUnit.MILLISECONDS);
    }

    public ZipEntry setLastAccessTime(FileTime fileTime) {
        this.accessTime = Objects.requireNonNull(fileTime, "lastAccessTime");
        return this;
    }

    public FileTime getLastAccessTime() {
        return this.accessTime;
    }

    public ZipEntry setCreationTime(FileTime fileTime) {
        this.creationTime = Objects.requireNonNull(fileTime, "creationTime");
        return this;
    }

    public FileTime getCreationTime() {
        return this.creationTime;
    }

    public void setSize(long size) {
        if (size < 0L) {
            throw new IllegalArgumentException("invalid entry size");
        }
        this.size = size;
    }

    public long getSize() {
        return this.size;
    }

    public long getCompressedSize() {
        return this.compressedSize;
    }

    public void setCompressedSize(long compressedSize) {
        this.compressedSize = compressedSize;
    }

    public void setCrc(long crc) {
        if (crc < 0L || crc > 0xFFFFFFFFL) {
            throw new IllegalArgumentException("invalid entry crc-32");
        }
        this.crc = crc;
    }

    public long getCrc() {
        return this.crc;
    }

    public void setMethod(int method) {
        if (method != STORED && method != DEFLATED) {
            throw new IllegalArgumentException("invalid compression method");
        }
        this.method = method;
    }

    public int getMethod() {
        return this.method;
    }

    public void setExtra(byte[] extra) {
        this.setExtraFields(extra, false);
    }

    void setExtraFields(byte[] extra, boolean applyZip64Sizes) {
        if (extra != null) {
            if (extra.length > 0xFFFF) {
                throw new IllegalArgumentException("invalid extra field length");
            }
            int offset = 0;
            int length = extra.length;
            while (offset + 4 < length) {
                int tag = ZipUtils.readUnsignedShort(extra, offset);
                int fieldSize = ZipUtils.readUnsignedShort(extra, offset + 2);
                offset += 4;
                if (offset + fieldSize > length) {
                    break;
                }
                switch (tag) {
                    case ZipConstants64.ZIP64_EXTRA_ID:
                        if (applyZip64Sizes && fieldSize >= 16) {
                            this.size = ZipUtils.readLong(extra, offset);
                            this.compressedSize = ZipUtils.readLong(extra, offset + 8);
                        }
                        break;
                    case ZipConstants64.NTFS_EXTRA_ID:
                        if (fieldSize >= 32) {
                            int ntfsOffset = offset + 4;
                            if (ZipUtils.readUnsignedShort(extra, ntfsOffset) == ZipConstants64.ZIP64_TAG
                                    && ZipUtils.readUnsignedShort(extra, ntfsOffset + 2) == 24) {
                                this.modifiedTime = ZipUtils.windowsTimeToFileTime(ZipUtils.readLong(extra, ntfsOffset + 4));
                                this.accessTime = ZipUtils.windowsTimeToFileTime(ZipUtils.readLong(extra, ntfsOffset + 12));
                                this.creationTime = ZipUtils.windowsTimeToFileTime(ZipUtils.readLong(extra, ntfsOffset + 20));
                            }
                        }
                        break;
                    case ZipConstants64.EXTENDED_TIMESTAMP_EXTRA_ID:
                        int flags = Byte.toUnsignedInt(extra[offset]);
                        int pos = 1;
                        if ((flags & ZipConstants64.MODIFIED_TIME_FLAG) != 0 && 5 <= fieldSize) {
                            this.modifiedTime = ZipUtils.unixTimeToFileTime(ZipUtils.readUnsignedInt(extra, offset + 1));
                            pos += 4;
                        }
                        if ((flags & ZipConstants64.ACCESS_TIME_FLAG) != 0 && pos + 4 <= fieldSize) {
                            this.accessTime = ZipUtils.unixTimeToFileTime(ZipUtils.readUnsignedInt(extra, offset + pos));
                            pos += 4;
                        }
                        if ((flags & ZipConstants64.CREATION_TIME_FLAG) != 0 && pos + 4 <= fieldSize) {
                            this.creationTime = ZipUtils.unixTimeToFileTime(ZipUtils.readUnsignedInt(extra, offset + pos));
                        }
                        break;
                    default:
                        break;
                }
                offset += fieldSize;
            }
        }
        this.extra = extra;
    }

    public byte[] getExtra() {
        return this.extra;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getComment() {
        return this.comment;
    }

    public boolean isDirectory() {
        return this.name.endsWith("/");
    }

    @Override
    public String toString() {
        return this.getName();
    }

    @Override
    public int hashCode() {
        return this.name.hashCode();
    }

    @Override
    public Object clone() {
        try {
            ZipEntry copy = (ZipEntry) super.clone();
            copy.extra = this.extra == null ? null : this.extra.clone();
            return copy;
        } catch (CloneNotSupportedException ex) {
            throw new InternalError(ex);
        }
    }
}
