package com.barbaroskoca.inmemorypubsub;

public class InMemoryPubSub {
    public static void main(String[] args) {
        PubSubService broker = new PubSubService();

        Subscriber emailService = new Subscriber() {
            @Override
            public void onMessage(String topic, Object message) {
                System.out.println("Email service received " + message);
            }
            
            @Override
            public String getId() { return "Email_1"; }
        };

        broker.subscribe ("[Alerts]", emailService);
        broker.publish("[Alerts]", "Email is not valid!");
    }
}
