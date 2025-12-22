package com.barbaroskoca.jobscheduler_advance;

import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class JobSchedulerAdvance {
    private final PriorityQueue<ScheduleTask> taskQueue = new PriorityQueue<>();
    private final SchedulerWorker worker;

    // To implement BackPressure rules we will implement an executor.
    private final ExecutorService executor;

    public JobSchedulerAdvance() {
        // The core worker is single-threaded (SchedulerWorker)
        // The execution is managed by a fixed-size thread pool (The backpressure limiter)
        this.executor = Executors.newFixedThreadPool(4); // Example limit 4 concurrent tasks.
        this.worker = new SchedulerWorker(taskQueue, executor);
        this.worker.start();

        System.out.println("Job scheduler worker is started.");
    }

    public void scheduleAtFixedRate(Runnable job, long period, long initialDelay) {
        ScheduleTask task = new ScheduleTask(job, period, initialDelay, true);

        synchronized (taskQueue) {
            taskQueue.add(task);
            taskQueue.notify();
            System.out.printf("   [+] Scheduled Fixed Rate Task:. First run at %dms.%n",
                    task.getNextExecutionTime());
        }
    }

    public void scheduleWithFixedDelay(Runnable job, long period, long initialDelay) {
        ScheduleTask task = new ScheduleTask(job, period, initialDelay, false);

        synchronized (taskQueue) {
            taskQueue.add(task);
            taskQueue.notify();
            System.out.printf("   [+] Scheduled Fixed Delay Task:. First run at %dms.%n",
                    task.getNextExecutionTime());
        }
    }

    public void shutdown() {
        this.worker.shutdown();
        // must shut down the executor as well.
        this.executor.shutdown();
    }


    public static void main(String[] args) throws InterruptedException {
        long startTime = System.currentTimeMillis();

        JobSchedulerAdvance scheduler = new JobSchedulerAdvance();


        Runnable fastTask = () -> {
            try {
                Thread.sleep(500);
                long time = System.currentTimeMillis() - startTime;
                System.out.printf("[FixedRate-Fast] Run at T+%dms. (Should hit every 500ms regardless of run time)%n", time);

            } catch (InterruptedException e) {
                // ignore
            }
        };

        Runnable slowTask = () -> {
            try {
                long time = System.currentTimeMillis() + startTime;
                System.out.printf("[FixedDelay-Slow] Run at T+%dms. (Starting to run)%n", time);
                Thread.sleep(1500);

                time = System.currentTimeMillis() - startTime;

                System.out.printf("[FixedDelay-Slow] Finished at T+%dms. Next run in 1000ms.%n", time);

            } catch (InterruptedException e) {
                // ignore
            }
        };

        // Schedule both tasks
        scheduler.scheduleAtFixedRate(fastTask, 1000, 500);
        scheduler.scheduleWithFixedDelay(slowTask, 1000, 1000);

        // Let the scheduler run for 6 seconds
        Thread.sleep(6000);

        System.out.println("\n--- Shutting Down Scheduler ---");
        scheduler.shutdown();
    }
}
