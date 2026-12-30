import java.nio.charset.Charset;
import java.util.Arrays;

public final class FixedByteUtils {

    private static final Charset MS932 = Charset.forName("MS932");

    public static byte[] toFixedBytes(String src, int maxBytes, boolean withShift) {
        byte[] out = new byte[maxBytes];
        Arrays.fill(out, (byte) 0x20);
        if (src == null) return out;

        int pos = 0;
        boolean inFull = false;
        for (int i = 0; i < src.length() && pos < maxBytes; i++) {
            char c = src.charAt(i);
            if (c < 0x80) {
                if (withShift && inFull) { out[pos++] = 0x0F; inFull = false; }
                if (pos < maxBytes) out[pos++] = (byte) c;
                continue;
            }
            byte[] b = String.valueOf(c).getBytes(MS932);
            if (withShift && (b.length > 1) != inFull) {
                out[pos++] = (byte) ((inFull = !inFull) ? 0x0E : 0x0F);
            }
            for (int j = 0; j < b.length && pos < maxBytes; j++) {
                out[pos++] = b[j];
            }
        }
        if (withShift && inFull && pos < maxBytes) out[pos] = 0x0F;
        return out;
    }

    public static boolean isSpaceAt(byte[] buf, int idx) {
        if (idx < 0 || idx >= buf.length) return false;
        byte v = buf[idx];
        if (v == 0x20) return true;
        if (v != (byte) 0x81 && v != 0x40) return false;
        for (int i = 0, step; i <= idx; i += step) {
            int b = buf[i] & 0xFF;
            step = (((b >= 0x81 && b <= 0x9F) || (b >= 0xE0 && b <= 0xFC)) && i + 1 < buf.length) ? 2 : 1;
            if (idx < i + step) return step == 2 && b == 0x81 && buf[i + 1] == 0x40;
        }
        return false;
    }
}


byte[] buf = FixedByteUtils.toFixedBytes(input, 13, true);
for (int i = 0; i < buf.length; i++) {
    if (FixedByteUtils.isSpaceAt(buf, i)) {
        // nhánh = SPACE
    } else {
        int b = buf[i] & 0xFF; // nhánh khác SPACE
    }
}