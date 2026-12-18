package com.mobilepilot.agent;

public final class PerformanceChecks {
    static int count;
    static void expect(boolean ok,String why){if(!ok)throw new AssertionError(why);count++;}
    public static void main(String[] args){
        CapturePolicy p=new CapturePolicy();
        expect(p.due(0,false,true)==0,"Immediate first request");
        p.started(0);
        expect(p.due(0,false,false)==1050,"Heartbeat");
        p.changed(20);p.changed(40);
        expect(p.due(40,false,false)==300,"Coalesce and rate limit");
        expect(p.due(40,true,true)==1800,"Thermal cap applies even to demands");
        p.started(300);
        expect(p.due(310,false,false)==1350,"Dirty reset");
        p.changed(710);
        expect(p.due(710,false,false)==765,"Event debounce after rate limit");
        expect(p.due(720,false,true)==720,"Direct request skips debounce");
        PerformanceStats stats=new PerformanceStats();
        stats.tree(2_000_000);stats.tree(4_000_000);
        stats.encode(5_000_000,true);stats.encode(9_000_000,false);stats.sent(1024);
        expect(stats.summary().contains("3.0 ms (2)"),"Average");
        expect(stats.summary().contains("GPU frames: 1 · CPU: 1"),"Actual backend counts");
        expect(stats.summary().contains("1 KiB"),"Image bytes");
        // Deterministic scheduling simulation: identical events every 100 ms for 10 seconds.
        CapturePolicy sim=new CapturePolicy();
        int work=0;
        for(long t=0;t<10000;t+=5){
            if(t%100==0)sim.changed(t);
            if(sim.due(t,false,false)==t){sim.started(t);work++;}
        }
        expect(work<=34&&work>=30,"Bounded capture workload under animation");
        System.out.println(count+" performance policy checks passed");
        System.out.println("Simulated 10s animation: "+work+" capture starts (not actual hardware latency)");
    }
}
