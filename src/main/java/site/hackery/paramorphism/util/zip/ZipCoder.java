package site.hackery.paramorphism.util.zip;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class ZipCoder {
    private final Charset charset;
    private final boolean utf8;
    private CharsetEncoder encoder;

    private ZipCoder(Charset charset) {
        this.charset = charset;
        this.utf8 = charset.name().equals(StandardCharsets.UTF_8.name());
    }

    static ZipCoder forCharset(Charset charset) {
        return new ZipCoder(charset);
    }

    byte[] encode(String text) {
        CharsetEncoder charsetEncoder = getEncoder().reset();
        char[] chars = text.toCharArray();
        int maxBytes = (int) ((float) chars.length * charsetEncoder.maxBytesPerChar());
        byte[] output = new byte[maxBytes];
        if (maxBytes == 0) {
            return output;
        }
        ByteBuffer byteBuffer = ByteBuffer.wrap(output);
        CharBuffer charBuffer = CharBuffer.wrap(chars);
        CoderResult result = charsetEncoder.encode(charBuffer, byteBuffer, true);
        if (!result.isUnderflow()) {
            throw new IllegalArgumentException(result.toString());
        }
        result = charsetEncoder.flush(byteBuffer);
        if (!result.isUnderflow()) {
            throw new IllegalArgumentException(result.toString());
        }
        return byteBuffer.position() == output.length ? output : Arrays.copyOf(output, byteBuffer.position());
    }

    boolean isUtf8() {
        return this.utf8;
    }

    private CharsetEncoder getEncoder() {
        if (this.encoder == null) {
            this.encoder = this.charset.newEncoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
        }
        return this.encoder;
    }
}
