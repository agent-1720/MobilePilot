package com.mobilepilot.agent;

/** Bounded provider backoff. Local actions never consume this budget. */
final class CloudBudget {
    private long nextRequest,blockedUntil;
    long spacing(long now){return Math.max(0,nextRequest-now);}
    long cooldown(long now){return Math.max(0,blockedUntil-now);}
    void requested(long now){nextRequest=now+1200;}
    void limited(long now,String retryAfter){
        long seconds=60;
        try{seconds=Math.max(1,Math.min(86400,Long.parseLong(retryAfter)));}catch(Exception ignored){}
        blockedUntil=Math.max(blockedUntil,now+seconds*1000);
    }
}
