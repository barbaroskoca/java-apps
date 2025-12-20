package com.barbaroskoca.jobschedulerprep;

// Fix to compare: publish via volatile (static volatile Holder shared;) or synchronize publication/access.
public class UnsafePublicationRaceFix {
    static volatile Holder shared; // published without synchronization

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
        > Task :com.barbaroskoca.jobschedulerprep.UnsafePublicationRaceFix.main()
        Anomalies: 0
         */
    }
}
