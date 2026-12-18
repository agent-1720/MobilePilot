package com.mobilepilot.agent;

/** At most one executor owns a command. All transitions run on the main looper. */
final class TurnGate {
    enum Owner { IDLE, HEARING, LOCAL, LIVE, PLANNER }
    private Owner owner=Owner.IDLE;
    private int generation;
    private boolean progressed;
    Owner owner(){return owner;}
    int token(){return generation;}
    boolean live(int token){return token==generation&&owner==Owner.LIVE;}
    void reset(){generation++;owner=Owner.IDLE;progressed=false;}
    void hearing(){reset();owner=Owner.HEARING;}
    void claim(boolean direct,boolean stream){
        if(owner!=Owner.HEARING)throw new IllegalStateException("No fresh instruction");
        owner=direct?Owner.LOCAL:stream?Owner.LIVE:Owner.PLANNER;
    }
    void acted(){if(owner==Owner.LIVE)progressed=true;}
    boolean resume(int token,boolean screenChanged){
        if(!live(token)||!progressed||!screenChanged)return false;
        owner=Owner.PLANNER;
        return true;
    }
    boolean fallback(int token){
        if(!live(token)||progressed)return false;
        owner=Owner.PLANNER;
        return true;
    }
}
