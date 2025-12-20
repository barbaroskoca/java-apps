package com.barbaroskoca.jobschedulerprep;

// What you’ll see: another thread observes default values (like 0 or null) even though the constructor “set them”.
public class UnsafePublicationRace {
    static Holder shared; // published without synchronization

    static class Holder {
        int a;
        int b;
        Holder() {
            a = 1;
            b = 2;
        }
    }

    public static void main(String[] args) throws Exception {
        Thread writer = new Thread(() -> {
            for (int i = 0; i < 5_000_000; i++) shared = new Holder();
        });

        Thread reader = new Thread(() -> {
            int anomalies = 0;
            for (int i = 0; i < 5_000_000; i++) {
                Holder h = shared;
                if (h != null && (h.a != 1 || h.b != 2)) anomalies++;
            }
            System.out.println("Anomalies: " + anomalies);
        });

        writer.start(); reader.start();
        writer.join(); reader.join();

        /* result
        > Task :com.barbaroskoca.jobschedulerprep.UnsafePublicationRace.main()
        Anomalies: 2
         */
    }
}
