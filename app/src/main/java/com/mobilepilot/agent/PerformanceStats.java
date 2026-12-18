package com.mobilepilot.agent;

import java.util.Locale;

/** Only durations and counters are recorded. No images, keys or user text. */
final class PerformanceStats {
    private long captureCount,captureNs,encodeCount,encodeNs,treeCount,treeNs,clickCount,clickNs,gpu,cpu,events,frames,bytes;
    synchronized void tree(long ns){treeCount++;treeNs+=ns;}
    synchronized void capture(long ns){captureCount++;captureNs+=ns;}
    synchronized void encode(long ns,boolean accelerated){encodeCount++;encodeNs+=ns;if(accelerated)gpu++;else cpu++;}
    synchronized void clicked(long ns){clickCount++;clickNs+=ns;}
    synchronized void event(){events++;}
    synchronized void sent(int size){frames++;bytes+=size;}
    private String avg(long n,long ns){return n==0?"—":String.format(Locale.ROOT,"%.1f ms",ns/(1e6*n));}
    synchronized String summary(){
        return "Session measurements\nUI snapshot: "+avg(treeCount,treeNs)+" ("+treeCount+")\nWindow capture: "+avg(captureCount,captureNs)+" ("+captureCount+")\nResize + encode: "+avg(encodeCount,encodeNs)+" ("+encodeCount+")\nClick dispatch: "+avg(clickCount,clickNs)+" ("+clickCount+")\nGPU frames: "+gpu+" · CPU: "+cpu+"\nUI events: "+events+" · Sent frames: "+frames+"\nImage data: "+(bytes/1024)+" KiB";
    }
}
