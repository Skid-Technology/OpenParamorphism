package site.hackery.paramorphism.util.zip;

public interface ZipConstants64 {
    long ZIP64_END_SIGNATURE = 0x06064B50L;
    long ZIP64_LOCATOR_SIGNATURE = 0x07064B50L;
    int ZIP64_END_HEADER_SIZE = 56;
    int ZIP64_EXTRA_ID = 1;
    int ZIP64_ENTRY_COUNT_SENTINEL = 0xFFFF;
    long ZIP64_SIZE_SENTINEL = 0xFFFFFFFFL;
    int UTF8_FLAG = 2048;
    int ZIP64_TAG = 1;
    int NTFS_EXTRA_ID = 10;
    int EXTENDED_TIMESTAMP_EXTRA_ID = 21589;
    int MODIFIED_TIME_FLAG = 1;
    int ACCESS_TIME_FLAG = 2;
    int CREATION_TIME_FLAG = 4;
}
