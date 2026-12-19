package com.mobilepilot.agent;

import java.util.*;

/** Rank only recognized conversation titles, never arbitrary accessibility children. */
final class ChatRows {
    static final class Row {
        final int owner,id,y;
        final String name;
        Row(int owner,int id,int y,String name){
            this.owner=owner;this.id=id;this.y=y;this.name=name.trim();
        }
    }
    private String snapshot;
    boolean snapshotExists(){return snapshot!=null;}
    private long since;
    private int window;
    boolean ambiguous;
    Row stable(List<Row> raw,int ordinal,String name,int windowId,long now){
        Map<Integer,Row> grouped=new HashMap<>();
        for(Row r:raw){
            if(r.owner<0||r.name.isEmpty())return reset();
            Row old=grouped.put(r.owner,r);
            if(old!=null&&!old.name.equals(r.name))return reject();
        }
        List<Row> rows=new ArrayList<>(grouped.values());
        rows.sort(Comparator.comparingInt(r->r.y));
        if(rows.isEmpty()||rows.size()<ordinal)return reset();
        StringBuilder order=new StringBuilder();
        Row match=null;
        String wanted=ordinal>0?rows.get(ordinal-1).name:name;
        int y=Integer.MIN_VALUE;
        for(Row row:rows){
            if(y==row.y)return reject();
            y=row.y;
            order.append(row.name.length()).append('/').append(row.name);
            if(row.name.equalsIgnoreCase(wanted)){
                if(match!=null)return reject();
                match=row;
            }
        }
        if(match==null)return reset();
        String current=order.toString();
        if(snapshot==null){snapshot=current;since=now;window=windowId;return null;}
        if(window!=windowId||!current.equals(snapshot))return reject();
        return now-since>=350?match:null;
    }
    private Row reset(){if(snapshot!=null)ambiguous=true;return null;}
    private Row reject(){ambiguous=true;return null;}
}
