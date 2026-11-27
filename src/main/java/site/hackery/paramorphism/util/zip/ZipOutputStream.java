package site.hackery.paramorphism.util.zip;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Vector;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.ZipException;

public class ZipOutputStream extends DeflaterOutputStream implements ZipConstants {
    public static final int STORED = 0;
    public static final int DEFLATED = 8;

    private static final boolean inhibitZip64 =
            Boolean.parseBoolean(System.getProperty("jdk.util.zip.inhibitZip64", "false"));

    private EntryRecord currentEntry;
    private final Vector<EntryRecord> entries = new Vector<>();
    private final HashSet<String> entryNames = new HashSet<>();
    private final CRC32 crc = new CRC32();
    private long writtenBytes = 0L;
    private long entryDataOffset = 0L;
    private byte[] comment;
    private int defaultMethod = DEFLATED;
    private boolean finished;
    private boolean closed = false;
    private final ZipCoder coder;
    private ZipDataDescriptorTransformers dataDescriptorTransformers;

    public ZipOutputStream(OutputStream outputStream) {
        this(outputStream, StandardCharsets.UTF_8);
    }

    public ZipOutputStream(OutputStream outputStream, Charset charset) {
        super(outputStream, new Deflater(Deflater.DEFAULT_COMPRESSION, true));
        if (charset == null) {
            throw new NullPointerException("charset is null");
        }
        this.coder = ZipCoder.forCharset(charset);
    }

    private static int versionNeeded(ZipEntry entry) throws ZipException {
        switch (entry.method) {
            case STORED:
                return 10;
            case DEFLATED:
                return 20;
            default:
                throw new ZipException("unsupported compression method");
        }
    }

    private void ensureOpen() throws IOException {
        if (this.closed) {
            throw new IOException("Stream closed");
        }
    }

    public void setComment(String comment) {
        if (comment != null) {
            this.comment = this.coder.encode(comment);
            if (this.comment.length > 0xFFFF) {
                throw new IllegalArgumentException("ZIP file comment too long.");
            }
        }
    }

    public void setMethod(int defaultMethod) {
        if (defaultMethod != DEFLATED && defaultMethod != STORED) {
            throw new IllegalArgumentException("invalid compression method");
        }
        this.defaultMethod = defaultMethod;
    }

    public void setLevel(int level) {
        this.def.setLevel(level);
    }

    public void putNextEntry(ZipEntry entry) throws IOException {
        this.ensureOpen();
        if (this.currentEntry != null) {
            this.closeEntry();
        }
        if (entry.extendedDosTime == -1L) {
            entry.setTime(System.currentTimeMillis());
        }
        if (entry.method == -1) {
            entry.method = this.defaultMethod;
        }
        entry.flags = 0;
        switch (entry.method) {
            case STORED:
                if (entry.size == -1L) {
                    entry.size = entry.compressedSize;
                } else if (entry.compressedSize == -1L) {
                    entry.compressedSize = entry.size;
                } else if (entry.size != entry.compressedSize) {
                    throw new ZipException("STORED entry where compressed != uncompressed size");
                }
                if (entry.size == -1L || entry.crc == -1L) {
                    throw new ZipException("STORED entry missing size, compressed size, or crc-32");
                }
                break;
            case DEFLATED:
                if (entry.size == -1L || entry.compressedSize == -1L || entry.crc == -1L) {
                    entry.flags = 8;
                }
                break;
            default:
                throw new ZipException("unsupported compression method");
        }
        if (!this.entryNames.add(entry.name)) {
            throw new ZipException("duplicate entry: " + entry.name);
        }
        if (this.coder.isUtf8()) {
            entry.flags |= ZipConstants64.UTF8_FLAG;
        }
        this.currentEntry = new EntryRecord(entry, this.writtenBytes);
        this.entries.add(this.currentEntry);
        this.writeLocalHeader(this.currentEntry);
    }

    public void closeEntry() throws IOException {
        this.ensureOpen();
        if (this.currentEntry == null) {
            return;
        }
        ZipEntry entry = this.currentEntry.entry;
        switch (entry.method) {
            case STORED:
                if (entry.size != this.writtenBytes - this.entryDataOffset) {
                    throw new ZipException("invalid entry size (expected " + entry.size + " but got "
                            + (this.writtenBytes - this.entryDataOffset) + " bytes)");
                }
                if (entry.crc != this.crc.getValue()) {
                    throw new ZipException("invalid entry crc-32 (expected 0x" + Long.toHexString(entry.crc)
                            + " but got 0x" + Long.toHexString(this.crc.getValue()) + ")");
                }
                break;
            case DEFLATED:
                this.def.finish();
                while (!this.def.finished()) {
                    this.deflate();
                }
                if ((entry.flags & 8) == 0) {
                    if (entry.size != this.def.getBytesRead()) {
                        throw new ZipException("invalid entry size (expected " + entry.size
                                + " but got " + this.def.getBytesRead() + " bytes)");
                    }
                    if (entry.compressedSize != this.def.getBytesWritten()) {
                        throw new ZipException("invalid entry compressed size (expected " + entry.compressedSize
                                + " but got " + this.def.getBytesWritten() + " bytes)");
                    }
                    if (entry.crc != this.crc.getValue()) {
                        throw new ZipException("invalid entry CRC-32 (expected 0x" + Long.toHexString(entry.crc)
                                + " but got 0x" + Long.toHexString(this.crc.getValue()) + ")");
                    }
                } else {
                    entry.size = this.def.getBytesRead();
                    entry.compressedSize = this.def.getBytesWritten();
                    entry.crc = this.crc.getValue();
                    this.writeDataDescriptor(entry);
                }
                this.def.reset();
                this.writtenBytes += entry.compressedSize;
                break;
            default:
                throw new ZipException("invalid compression method");
        }
        this.crc.reset();
        this.currentEntry = null;
    }

    @Override
    public synchronized void write(byte[] bytes, int off, int len) throws IOException {
        this.ensureOpen();
        if (off < 0 || len < 0 || off > bytes.length - len) {
            throw new IndexOutOfBoundsException();
        }
        if (len == 0) {
            return;
        }
        if (this.currentEntry == null) {
            throw new ZipException("no current ZIP entry");
        }
        ZipEntry entry = this.currentEntry.entry;
        switch (entry.method) {
            case STORED:
                this.writtenBytes += len;
                if (this.writtenBytes - this.entryDataOffset > entry.size) {
                    throw new ZipException("attempt to write past end of STORED entry");
                }
                this.out.write(bytes, off, len);
                break;
            case DEFLATED:
                super.write(bytes, off, len);
                break;
            default:
                throw new ZipException("invalid compression method");
        }
        this.crc.update(bytes, off, len);
    }

    @Override
    public void finish() throws IOException {
        this.ensureOpen();
        if (this.finished) {
            return;
        }
        if (this.currentEntry != null) {
            this.closeEntry();
        }
        long centralDirectoryOffset = this.writtenBytes;
        for (EntryRecord record : this.entries) {
            this.writeCentralHeader(record);
        }
        this.writeEndRecord(centralDirectoryOffset, this.writtenBytes - centralDirectoryOffset);
        this.finished = true;
    }

    @Override
    public void close() throws IOException {
        if (!this.closed) {
            try {
                super.close();
            } finally {
                this.def.end();
                this.closed = true;
            }
        }
    }

    private void writeLocalHeader(EntryRecord record) throws IOException {
        ZipEntry entry = record.entry;
        int flags = entry.flags;
        boolean zip64 = false;
        int extraLength = this.getExtraLength(entry.extra);

        this.writeInt(LOCAL_HEADER_SIGNATURE);
        if ((flags & 8) == 8) {
            this.writeShort(versionNeeded(entry));
            this.writeShort(flags);
            this.writeShort(entry.method);
            this.writeInt(entry.extendedDosTime);
            this.writeInt(0L);
            this.writeInt(0L);
            this.writeInt(0L);
        } else {
            if (entry.compressedSize < ZipConstants64.ZIP64_SIZE_SENTINEL
                    && entry.size < ZipConstants64.ZIP64_SIZE_SENTINEL) {
                this.writeShort(versionNeeded(entry));
            } else {
                zip64 = true;
                this.writeShort(45);
            }
            this.writeShort(flags);
            this.writeShort(entry.method);
            this.writeInt(entry.extendedDosTime);
            this.writeInt(entry.crc);
            if (zip64) {
                this.writeInt(ZipConstants64.ZIP64_SIZE_SENTINEL);
                this.writeInt(ZipConstants64.ZIP64_SIZE_SENTINEL);
                extraLength += 20;
            } else {
                this.writeInt(entry.compressedSize);
                this.writeInt(entry.size);
            }
        }

        byte[] encodedName = this.coder.encode(entry.name);
        this.writeShort(encodedName.length);

        int timestampBytes = 0;
        int timestampFlags = 0;
        if (entry.modifiedTime != null) {
            timestampBytes += 4;
            timestampFlags |= ZipConstants64.MODIFIED_TIME_FLAG;
        }
        if (entry.accessTime != null) {
            timestampBytes += 4;
            timestampFlags |= ZipConstants64.ACCESS_TIME_FLAG;
        }
        if (entry.creationTime != null) {
            timestampBytes += 4;
            timestampFlags |= ZipConstants64.CREATION_TIME_FLAG;
        }
        if (timestampFlags != 0) {
            extraLength += timestampBytes + 5;
        }

        this.writeShort(extraLength);
        this.writeBytes(encodedName, 0, encodedName.length);

        if (zip64) {
            this.writeShort(ZipConstants64.ZIP64_EXTRA_ID);
            this.writeShort(16);
            this.writeLong(entry.size);
            this.writeLong(entry.compressedSize);
        }

        if (timestampFlags != 0) {
            this.writeShort(ZipConstants64.EXTENDED_TIMESTAMP_EXTRA_ID);
            this.writeShort(timestampBytes + 1);
            this.writeByte(timestampFlags);
            if (entry.modifiedTime != null) {
                this.writeInt(ZipUtils.fileTimeToUnixTime(entry.modifiedTime));
            }
            if (entry.accessTime != null) {
                this.writeInt(ZipUtils.fileTimeToUnixTime(entry.accessTime));
            }
            if (entry.creationTime != null) {
                this.writeInt(ZipUtils.fileTimeToUnixTime(entry.creationTime));
            }
        }

        this.writeExtra(entry.extra);
        this.entryDataOffset = this.writtenBytes;
    }

    public void setDataDescriptorTransformers(@Nullable ZipDataDescriptorTransformers dataDescriptorTransformers) {
        this.dataDescriptorTransformers = dataDescriptorTransformers;
    }

    public ZipDataDescriptorTransformers getDataDescriptorTransformers() {
        return this.dataDescriptorTransformers;
    }

    private void writeDataDescriptor(ZipEntry entry) throws IOException {
        if (this.dataDescriptorTransformers != null) {
            if (this.dataDescriptorTransformers.getCrcTransformer() != null) {
                entry.crc = this.dataDescriptorTransformers.getCrcTransformer().invoke(entry.crc);
            }
            if (this.dataDescriptorTransformers.getCompressedSizeTransformer() != null) {
                entry.compressedSize = this.dataDescriptorTransformers.getCompressedSizeTransformer().invoke(entry.compressedSize);
            }
            if (this.dataDescriptorTransformers.getSizeTransformer() != null) {
                entry.size = this.dataDescriptorTransformers.getSizeTransformer().invoke(entry.size);
            }
        }

        this.writeInt(DATA_DESCRIPTOR_SIGNATURE);
        this.writeInt(entry.crc);
        if (entry.compressedSize < ZipConstants64.ZIP64_SIZE_SENTINEL
                && entry.size < ZipConstants64.ZIP64_SIZE_SENTINEL) {
            this.writeInt(entry.compressedSize);
            this.writeInt(entry.size);
        } else {
            this.writeLong(entry.compressedSize);
            this.writeLong(entry.size);
        }
    }

    private void writeCentralHeader(EntryRecord record) throws IOException {
        ZipEntry entry = record.entry;
        int flags = entry.flags;
        int versionNeeded = versionNeeded(entry);
        long compressedSize = entry.compressedSize;
        long size = entry.size;
        long offset = record.offset;
        int zip64ExtraSize = 0;
        boolean zip64 = false;

        if (entry.compressedSize >= ZipConstants64.ZIP64_SIZE_SENTINEL) {
            compressedSize = ZipConstants64.ZIP64_SIZE_SENTINEL;
            zip64ExtraSize += 8;
            zip64 = true;
        }
        if (entry.size >= ZipConstants64.ZIP64_SIZE_SENTINEL) {
            size = ZipConstants64.ZIP64_SIZE_SENTINEL;
            zip64ExtraSize += 8;
            zip64 = true;
        }
        if (record.offset >= ZipConstants64.ZIP64_SIZE_SENTINEL || record.offset < 0L) {
            offset = ZipConstants64.ZIP64_SIZE_SENTINEL;
            zip64ExtraSize += 8;
            zip64 = true;
        }

        this.writeInt(CENTRAL_DIRECTORY_SIGNATURE);
        if (zip64) {
            this.writeShort(45);
            this.writeShort(45);
        } else {
            this.writeShort(versionNeeded);
            this.writeShort(versionNeeded);
        }

        this.writeShort(flags);
        this.writeShort(entry.method);
        this.writeInt(entry.extendedDosTime);
        this.writeInt(entry.crc);
        this.writeInt(compressedSize);
        this.writeInt(size);

        byte[] encodedName = this.coder.encode(entry.name);
        this.writeShort(encodedName.length);

        int extraLength = this.getExtraLength(entry.extra);
        if (zip64) {
            extraLength += zip64ExtraSize + 4;
        }

        int timestampFlags = 0;
        if (entry.modifiedTime != null) {
            extraLength += 4;
            timestampFlags = ZipConstants64.MODIFIED_TIME_FLAG;
        }
        if (entry.accessTime != null) {
            timestampFlags |= ZipConstants64.ACCESS_TIME_FLAG;
        }
        if (entry.creationTime != null) {
            timestampFlags |= ZipConstants64.CREATION_TIME_FLAG;
        }
        if (timestampFlags != 0) {
            extraLength += 5;
        }

        this.writeShort(extraLength);
        byte[] encodedComment;
        if (entry.comment != null) {
            encodedComment = this.coder.encode(entry.comment);
            this.writeShort(Math.min(encodedComment.length, 0xFFFF));
        } else {
            encodedComment = null;
            this.writeShort(0);
        }

        this.writeShort(0);
        this.writeShort(0);
        this.writeInt(0L);
        this.writeInt(offset);
        this.writeBytes(encodedName, 0, encodedName.length);

        if (zip64) {
            this.writeShort(ZipConstants64.ZIP64_EXTRA_ID);
            this.writeShort(zip64ExtraSize);
            if (size == ZipConstants64.ZIP64_SIZE_SENTINEL) {
                this.writeLong(entry.size);
            }
            if (compressedSize == ZipConstants64.ZIP64_SIZE_SENTINEL) {
                this.writeLong(entry.compressedSize);
            }
            if (offset == ZipConstants64.ZIP64_SIZE_SENTINEL) {
                this.writeLong(record.offset);
            }
        }

        if (timestampFlags != 0) {
            this.writeShort(ZipConstants64.EXTENDED_TIMESTAMP_EXTRA_ID);
            if (entry.modifiedTime != null) {
                this.writeShort(5);
                this.writeByte(timestampFlags);
                this.writeInt(ZipUtils.fileTimeToUnixTime(entry.modifiedTime));
            } else {
                this.writeShort(1);
                this.writeByte(timestampFlags);
            }
        }

        this.writeExtra(entry.extra);
        if (encodedComment != null) {
            this.writeBytes(encodedComment, 0, Math.min(encodedComment.length, 0xFFFF));
        }
    }

    private void writeEndRecord(long centralOffset, long centralSize) throws IOException {
        boolean zip64 = false;
        long recordedSize = centralSize;
        long recordedOffset = centralOffset;
        if (centralSize >= ZipConstants64.ZIP64_SIZE_SENTINEL) {
            recordedSize = ZipConstants64.ZIP64_SIZE_SENTINEL;
            zip64 = true;
        }
        if (centralOffset >= ZipConstants64.ZIP64_SIZE_SENTINEL) {
            recordedOffset = ZipConstants64.ZIP64_SIZE_SENTINEL;
            zip64 = true;
        }

        int entryCount = this.entries.size();
        if (entryCount >= ZipConstants64.ZIP64_ENTRY_COUNT_SENTINEL) {
            zip64 |= !inhibitZip64;
            if (zip64) {
                entryCount = ZipConstants64.ZIP64_ENTRY_COUNT_SENTINEL;
            }
        }

        if (zip64) {
            long zip64EndOffset = this.writtenBytes;
            this.writeInt(ZipConstants64.ZIP64_END_SIGNATURE);
            this.writeLong(44L);
            this.writeShort(45);
            this.writeShort(45);
            this.writeInt(0L);
            this.writeInt(0L);
            this.writeLong(this.entries.size());
            this.writeLong(this.entries.size());
            this.writeLong(centralSize);
            this.writeLong(centralOffset);
            this.writeInt(ZipConstants64.ZIP64_LOCATOR_SIGNATURE);
            this.writeInt(0L);
            this.writeLong(zip64EndOffset);
            this.writeInt(1L);
        }

        this.writeInt(END_RECORD_SIGNATURE);
        this.writeShort(0);
        this.writeShort(0);
        this.writeShort(entryCount);
        this.writeShort(entryCount);
        this.writeInt(recordedSize);
        this.writeInt(recordedOffset);
        if (this.comment != null) {
            this.writeShort(this.comment.length);
            this.writeBytes(this.comment, 0, this.comment.length);
        } else {
            this.writeShort(0);
        }
    }

    private int getExtraLength(byte[] extra) {
        if (extra == null) {
            return 0;
        }
        int skipped = 0;
        int totalLength = extra.length;
        int offset = 0;
        while (offset + 4 <= totalLength) {
            int tag = ZipUtils.readUnsignedShort(extra, offset);
            int fieldSize = ZipUtils.readUnsignedShort(extra, offset + 2);
            if (fieldSize < 0 || offset + 4 + fieldSize > totalLength) {
                break;
            }
            if (tag == ZipConstants64.EXTENDED_TIMESTAMP_EXTRA_ID || tag == ZipConstants64.ZIP64_EXTRA_ID) {
                skipped += fieldSize + 4;
            }
            offset += fieldSize + 4;
        }
        return totalLength - skipped;
    }

    private void writeExtra(byte[] extra) throws IOException {
        if (extra == null) {
            return;
        }
        int totalLength = extra.length;
        int offset = 0;
        while (offset + 4 <= totalLength) {
            int tag = ZipUtils.readUnsignedShort(extra, offset);
            int fieldSize = ZipUtils.readUnsignedShort(extra, offset + 2);
            if (fieldSize < 0 || offset + 4 + fieldSize > totalLength) {
                this.writeBytes(extra, offset, totalLength - offset);
                return;
            }
            if (tag != ZipConstants64.EXTENDED_TIMESTAMP_EXTRA_ID && tag != ZipConstants64.ZIP64_EXTRA_ID) {
                this.writeBytes(extra, offset, fieldSize + 4);
            }
            offset += fieldSize + 4;
        }
        if (offset < totalLength) {
            this.writeBytes(extra, offset, totalLength - offset);
        }
    }

    private void writeByte(int value) throws IOException {
        this.out.write(value & 0xFF);
        this.writtenBytes++;
    }

    private void writeShort(int value) throws IOException {
        this.out.write(value & 0xFF);
        this.out.write((value >>> 8) & 0xFF);
        this.writtenBytes += 2L;
    }

    private void writeInt(long value) throws IOException {
        this.out.write((int) (value & 0xFFL));
        this.out.write((int) ((value >>> 8) & 0xFFL));
        this.out.write((int) ((value >>> 16) & 0xFFL));
        this.out.write((int) ((value >>> 24) & 0xFFL));
        this.writtenBytes += 4L;
    }

    private void writeLong(long value) throws IOException {
        this.out.write((int) (value & 0xFFL));
        this.out.write((int) ((value >>> 8) & 0xFFL));
        this.out.write((int) ((value >>> 16) & 0xFFL));
        this.out.write((int) ((value >>> 24) & 0xFFL));
        this.out.write((int) ((value >>> 32) & 0xFFL));
        this.out.write((int) ((value >>> 40) & 0xFFL));
        this.out.write((int) ((value >>> 48) & 0xFFL));
        this.out.write((int) ((value >>> 56) & 0xFFL));
        this.writtenBytes += 8L;
    }

    private void writeBytes(byte[] bytes, int off, int len) throws IOException {
        super.out.write(bytes, off, len);
        this.writtenBytes += len;
    }

    private static class EntryRecord {
        final ZipEntry entry;
        final long offset;

        EntryRecord(ZipEntry entry, long offset) {
            this.entry = entry;
            this.offset = offset;
        }
    }
}
