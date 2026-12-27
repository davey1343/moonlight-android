package com.limelight.homeassistant;

/** One snapshot of streaming performance. Negative values mean "not known". */
public class StreamStats {
    public int width;
    public int height;
    public String format;
    public float fps;
    public float bitrateMbps;
    public int rttMs;
    public int rttVarianceMs;
    public float hostMs = -1;
    public float decodeMs = -1;
    public float dropsPct;

    /** Same estimate as the LG version: half the round trip, plus host and decoder time */
    public float getTotalLatencyMs() {
        float total = rttMs / 2.0f;
        if (hostMs > 0) {
            total += hostMs;
        }
        if (decodeMs > 0) {
            total += decodeMs;
        }
        return total;
    }
}
