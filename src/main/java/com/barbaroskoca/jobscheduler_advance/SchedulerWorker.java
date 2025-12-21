package com.barbaroskoca.jobscheduler_advance;

import java.util.PriorityQueue;

public class SchedulerWorker extends Thread {
    private final PriorityQueue<ScheduleTask> taskQueue;
    private volatile boolean running = true;

    public SchedulerWorker(PriorityQueue<ScheduleTask> taskQueue) {
        this.taskQueue = taskQueue;
    }

    @Override
    public void run() {
        while (running) {
            ScheduleTask task = null;
            long waitTime = 0;

            synchronized (taskQueue) {
                if (taskQueue.isEmpty()) {
                    waitTime = 0;
                } else {
                    task = taskQueue.peek();
                    long currentTime = System.currentTimeMillis();

                    waitTime = task.getNextExecutionTime() - currentTime;
                }

                if (waitTime > 0) {
                    try {
                        taskQueue.wait(waitTime);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    continue;
                }

                if (task != null && taskQueue.peek() == task) {
                    taskQueue.poll();
                } else {
                    continue;
                }

                if (task != null) {
                    long executionStart = System.currentTimeMillis();
                    task.getJob().run();

                    // Reschedule the task
                    if (task.getPeriod() > 0) {
                        task.updateNextExecutionTime(executionStart);

                        synchronized(taskQueue) {
                            taskQueue.add(task);

                            // Notify the waiting thread
                            taskQueue.notify();
                        }
                    }
                }
            }
        }
    }


    public void shutdown() {
        this.running = false;
        synchronized(taskQueue) {
            taskQueue.notify();
        }
    }
}
