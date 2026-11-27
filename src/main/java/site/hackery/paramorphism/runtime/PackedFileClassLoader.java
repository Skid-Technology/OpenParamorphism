package site.hackery.paramorphism.runtime;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

public class PackedFileClassLoader extends ClassLoader {
    private static final long GZIP_HEADER_MAGIC = 0x1F8B080000000000L;
    private byte[] packedBytes;

    public PackedFileClassLoader(ClassLoader parent, String resourceName, int unpackedSize) {
        super(parent);
        try {
            InputStream stream = parent.getResourceAsStream(resourceName);
            DataInputStream dataInputStream = new DataInputStream(stream);
            this.packedBytes = new byte[unpackedSize];
            dataInputStream.readFully(this.packedBytes, 0, stream.available());

            for (int i = 7; i >= 0; i--) {
                this.packedBytes[7 - i] = (byte) ((GZIP_HEADER_MAGIC >> (8 * i)) & 0xFFL);
            }

            stream.close();
            GZIPInputStream gzipInputStream = new GZIPInputStream(new ByteArrayInputStream(this.packedBytes.clone()));
            dataInputStream = new DataInputStream(gzipInputStream);
            dataInputStream.readFully(this.packedBytes);
            gzipInputStream.close();
        } catch (Exception ignored) {
            while (true) {
            }
        }
    }

    public Class<?> createClass(String name) throws ClassNotFoundException {
        try {
            return super.defineClass(name, this.packedBytes, 0, this.packedBytes.length);
        } catch (Exception ignored) {
            return super.findClass(name);
        }
    }
}
