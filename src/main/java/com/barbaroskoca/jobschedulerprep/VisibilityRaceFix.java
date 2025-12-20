package com.barbaroskoca.jobschedulerprep;

// Fix to compare: static volatile boolean running = true;
public class VisibilityRaceFix {
    static volatile boolean running = true; // <- not volatile

    public static void main(String[] args) throws Exception {
        Thread worker = new Thread(() -> {
            long x = 0;
            while (running) { // may be optimized/cached
                x++;
            }
            System.out.println("Stopped at x=" + x);
        });

        worker.start();

        Thread.sleep(100);
        running = false; // main thread writes, worker may not see

        worker.join(1000);
        System.out.println("Worker alive? " + worker.isAlive());
        /*
            > Task :com.barbaroskoca.jobschedulerprep.VisibilityRaceFix.main()
            Stopped at x=178912075
            Worker alive? false
         */
    }
}

