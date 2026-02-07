package com.barbaroskoca.inmemorypubsub;

public interface Subscriber {
    void onMessage(String topic, Object message);
    String getId();
}
