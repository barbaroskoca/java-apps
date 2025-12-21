package com.barbaroskoca.jobscheduler_advance;

public class ScheduleTask implements Comparable<ScheduleTask> {
    private final Runnable job;
    private final long period;
    private long nextExecutionTime;
    private final boolean fixedRate;

    public ScheduleTask(Runnable job, long period, long initialDelay, boolean fixedRate) {
        this.job = job;
        this.period = period;
        this.nextExecutionTime = System.currentTimeMillis() + initialDelay;
        this.fixedRate = fixedRate;
    }

    public Runnable getJob() {
        return this.job;
    }

    public long getPeriod() {
        return this.period;
    }

    public long getNextExecutionTime() {
        return this.nextExecutionTime;
    }

    public boolean isFixedRate() {
        return this.fixedRate;
    }

    public void updateNextExecutionTime(long actualExecutionTime) {
        if(this.isFixedRate()) {
            this.nextExecutionTime += this.period;
        } else {
            this.nextExecutionTime = actualExecutionTime + this.period;
        }
    }

    @Override
    public int compareTo(ScheduleTask other) {
        return Long.compare(this.nextExecutionTime, other.nextExecutionTime);
    }
}
