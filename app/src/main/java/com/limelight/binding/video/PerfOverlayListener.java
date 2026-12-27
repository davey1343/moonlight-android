package com.limelight.binding.video;

import com.limelight.homeassistant.StreamStats;

public interface PerfOverlayListener {
    void onPerfUpdate(final String text);

    boolean wantsStreamStats();
    void onStreamStats(StreamStats stats);
}
