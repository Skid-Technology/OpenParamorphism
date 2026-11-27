package site.hackery.paramorphism.util.zip;

import java.nio.file.attribute.FileTime;
import java.util.Date;
import java.util.concurrent.TimeUnit;

public class ZipUtils {
    private static final long DOS_TIME_BEFORE_1980 = (1L << 21) | (1L << 16);
    private static final long WINDOWS_EPOCH_MICROSECONDS = -11644473600000000L;

    public static FileTime windowsTimeToFileTime(long windowsTime) {
        return FileTime.from(windowsTime / 10L + WINDOWS_EPOCH_MICROSECONDS, TimeUnit.MICROSECONDS);
    }

    public static long fileTimeToWindowsTime(FileTime fileTime) {
        return (fileTime.to(TimeUnit.MICROSECONDS) - WINDOWS_EPOCH_MICROSECONDS) * 10L;
    }

    public static FileTime unixTimeToFileTime(long unixSeconds) {
        return FileTime.from(unixSeconds, TimeUnit.SECONDS);
    }

    public static long fileTimeToUnixTime(FileTime fileTime) {
        return fileTime.to(TimeUnit.SECONDS);
    }

    @SuppressWarnings("deprecation")
    private static long dosToJavaTime(long dosTime) {
        Date date = new Date(
                (int) (((dosTime >> 25) & 0x7FL) + 80L),
                (int) (((dosTime >> 21) & 0x0FL) - 1L),
                (int) ((dosTime >> 16) & 0x1FL),
                (int) ((dosTime >> 11) & 0x1FL),
                (int) ((dosTime >> 5) & 0x3FL),
                (int) ((dosTime << 1) & 0x3EL)
        );
        return date.getTime();
    }

    public static long extendedDosToJavaTime(long extendedDosTime) {
        long time = dosToJavaTime(extendedDosTime);
        return time + (extendedDosTime >> 32);
    }

    @SuppressWarnings("deprecation")
    private static long javaToDosTime(long time) {
        Date date = new Date(time);
        int year = date.getYear() + 1900;
        if (year < 1980) {
            return DOS_TIME_BEFORE_1980;
        }
        return (long) ((year - 1980) << 25
                | (date.getMonth() + 1) << 21
                | date.getDate() << 16
                | date.getHours() << 11
                | date.getMinutes() << 5
                | (date.getSeconds() >> 1));
    }

    public static long javaToExtendedDosTime(long time) {
        if (time < 0L) {
            return DOS_TIME_BEFORE_1980;
        }
        long dosTime = javaToDosTime(time);
        return dosTime != DOS_TIME_BEFORE_1980 ? dosTime + ((time % 2000L) << 32) : DOS_TIME_BEFORE_1980;
    }

    public static int readUnsignedShort(byte[] bytes, int offset) {
        return Byte.toUnsignedInt(bytes[offset]) | (Byte.toUnsignedInt(bytes[offset + 1]) << 8);
    }

    public static long readUnsignedInt(byte[] bytes, int offset) {
        return ((long) readUnsignedShort(bytes, offset) | ((long) readUnsignedShort(bytes, offset + 2) << 16)) & 0xFFFFFFFFL;
    }

    public static long readLong(byte[] bytes, int offset) {
        return readUnsignedInt(bytes, offset) | (readUnsignedInt(bytes, offset + 4) << 32);
    }
}
