package com.mobilepilot.agent;

/** Main-thread timing policy. Times are monotonic milliseconds. */
final class CapturePolicy {
    static final long MIN_INTERVAL=300, HEARTBEAT=1050, HOT_INTERVAL=1800, QUIET=55;
    private long last=-MIN_INTERVAL, dirtyAt=-1;
    void changed(long now){if(dirtyAt<0)dirtyAt=now;}
    void started(long now){last=now;dirtyAt=-1;}
    long due(long now,boolean hot,boolean demand){
        long minimum=hot?HOT_INTERVAL:MIN_INTERVAL;
        long wanted=demand?now:dirtyAt>=0?dirtyAt+QUIET:last+(hot?HOT_INTERVAL:HEARTBEAT);
        return Math.max(now,Math.max(last+minimum,wanted));
    }
}
