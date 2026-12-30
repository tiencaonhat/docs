public static byte[] toFixedBytes(String src, int maxBytes, Charset charset, boolean withShift) {
    byte[] out = new byte[maxBytes];
    Arrays.fill(out, (byte) 0x20);
    if (src == null) return out;

    int pos = 0;
    boolean inFull = false;
    for (int i = 0; i < src.length() && pos < maxBytes; i++) {
        byte[] b = String.valueOf(src.charAt(i)).getBytes(charset);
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