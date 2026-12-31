package com.miflix.native2.data;

/** One reminder per followed event, with a bounded grace window for OS-delayed alarms. */
public final class NotificationTimingRP325 {
    private NotificationTimingRP325() {}
    public static long at(long starts,boolean personal) {return personal?starts:starts-15*60_000L;}
    public static boolean due(long starts,long now,boolean timed,boolean cancelled,boolean delivered,boolean personal) {
        return starts>0 && timed && !cancelled && !delivered && now>=at(starts,personal) && now-starts<60*60_000L;
    }
}
