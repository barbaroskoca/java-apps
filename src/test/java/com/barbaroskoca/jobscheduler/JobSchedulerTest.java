package com.barbaroskoca.jobscheduler;

import org.junit.jupiter.api.Test;

public class JobSchedulerTest {
    @Test
    void testRunTask() throws InterruptedException {
        JobScheduler jobs = new JobScheduler();

        ScheduleTask task1 = new ScheduleTask("Task 1", System.currentTimeMillis() + 200, () -> System.out.println("Task 1 processed"));
        jobs.schedule(task1);

        ScheduleTask task2 = new ScheduleTask("Task 2", System.currentTimeMillis() + 400, () -> System.out.println("Task 2 processed"));
        jobs.schedule(task2);


        Thread.sleep(300);

        jobs.runDue(System.currentTimeMillis());

    }
}
