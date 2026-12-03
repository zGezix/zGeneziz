package com.example.isekaistatus.grok;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class WavUtil {
    /** PCM 16-bit mono → ไฟล์ WAV */
    public static byte[] toWav(short[] pcm, int sampleRate) {
        int dataLen = pcm.length * 2;
        ByteBuffer b = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R', 'I', 'F', 'F'}).putInt(36 + dataLen).put(new byte[]{'W', 'A', 'V', 'E'});
        b.put(new byte[]{'f', 'm', 't', ' '}).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(sampleRate).putInt(sampleRate * 2).putShort((short) 2).putShort((short) 16);
        b.put(new byte[]{'d', 'a', 't', 'a'}).putInt(dataLen);
        for (short s : pcm) b.putShort(s);
        return b.array();
    }

    private WavUtil() {}
}
