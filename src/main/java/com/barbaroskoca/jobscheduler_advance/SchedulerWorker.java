package com.barbaroskoca.jobscheduler_advance;

import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;

public class SchedulerWorker extends Thread {
    private final PriorityQueue<ScheduleTask> taskQueue;
    private volatile boolean running = true;
    private final ExecutorService executor;

    public SchedulerWorker(PriorityQueue<ScheduleTask> taskQueue, ExecutorService executor ) {
        this.taskQueue = taskQueue;
        this.executor = executor;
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
                    ScheduleTask finalTask = task;
                    executor.submit(() -> {
                        long executionStart = System.currentTimeMillis();
                        finalTask.getJob().run();

                        // Reschedule the task
                        if (finalTask.getPeriod() > 0 && running) {
                            finalTask.updateNextExecutionTime(executionStart);

                            synchronized (taskQueue) {
                                taskQueue.add(finalTask);

                                // Notify the waiting thread
                                taskQueue.notify();
                            }
                        }
                    });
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
