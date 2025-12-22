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
            // for Drift prevention
            long now = System.currentTimeMillis();

            this.nextExecutionTime += this.period;

            // Drift may occur if the execution starts later and later. The system clock and actual execution events drift/diverge.

            // To prevent it we wil check if the task is running more than one period late,
            // Then we skip one execution until it caught up the present time.

            while (this.nextExecutionTime < now) {
                System.out.println("DRIFT DETECTED skipping the job");

                this.nextExecutionTime += this.period;
            }

        } else {
            this.nextExecutionTime = actualExecutionTime + this.period;
        }
    }

    @Override
    public int compareTo(ScheduleTask other) {
        return Long.compare(this.nextExecutionTime, other.nextExecutionTime);
    }
}
