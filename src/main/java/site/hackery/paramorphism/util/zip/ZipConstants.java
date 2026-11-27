package site.hackery.paramorphism.util.zip;

public interface ZipConstants {
    long LOCAL_HEADER_SIGNATURE = 0x04034B50L;
    long DATA_DESCRIPTOR_SIGNATURE = 0x08074B50L;
    long CENTRAL_DIRECTORY_SIGNATURE = 0x02014B50L;
    long END_RECORD_SIGNATURE = 0x06054B50L;
}
