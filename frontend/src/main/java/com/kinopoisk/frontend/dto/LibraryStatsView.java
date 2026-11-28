package com.kinopoisk.frontend.dto;

public class LibraryStatsView {

    private long total;
    private long watching;
    private long completed;
    private long dropped;
    private long planned;

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public long getWatching() {
        return watching;
    }

    public void setWatching(long watching) {
        this.watching = watching;
    }

    public long getCompleted() {
        return completed;
    }

    public void setCompleted(long completed) {
        this.completed = completed;
    }

    public long getDropped() {
        return dropped;
    }

    public void setDropped(long dropped) {
        this.dropped = dropped;
    }

    public long getPlanned() {
        return planned;
    }

    public void setPlanned(long planned) {
        this.planned = planned;
    }
}
