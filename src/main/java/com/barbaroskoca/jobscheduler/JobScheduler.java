package com.barbaroskoca.jobscheduler;

import java.util.PriorityQueue;

class ScheduleTask implements Comparable<ScheduleTask> {
    private final String name;
    private final long runAtMillis;
    private final Runnable job;

    public ScheduleTask(String name, long runAtMillis, Runnable job) {
        this.name = name;
        this.runAtMillis = runAtMillis;
        this.job = job;
    }

    public String getName() {
        return this.name;
    }

    public long getRunAtMillis() {
        return this.runAtMillis;
    }

    public Runnable getJob() {
        return this.job;
    }

    @Override
    public int compareTo(ScheduleTask other) {
        return Long.compare(this.runAtMillis, other.runAtMillis);
    }
}


public class JobScheduler {
    private final PriorityQueue<ScheduleTask> queue = new PriorityQueue<>();

    public void schedule(ScheduleTask task) {
        queue.add(task);
        System.out.println("Scheduled task: " + task.getName());
    }

    public ScheduleTask getNextTask() {
        if (this.isEmpty()) {
            System.out.println("Queue is empty.");
            return null;
        }

        ScheduleTask nextTask = this.queue.poll();
        if(nextTask == null) {
            System.out.println("Error finding next task.");
            return null;
        }
        System.out.println("Executing task:" + nextTask.getName());
        return nextTask;
    }

    public boolean isEmpty() {
        return this.queue.isEmpty();
    }
    public void runDue(long nowMillis) {
        while (!this.isEmpty()) {
            ScheduleTask currentTask = this.getNextTask();

            System.out.println("Executed task: " + currentTask.getName());
        }
    }
}
