package com.tomato.tomato_backend.support;

/** Why an order is late. Used in customer answers and in the ops report. */
public enum DelayReason {
    NOT_DELAYED("The order is on schedule."),
    PAYMENT_PENDING("We are still waiting for the payment to be confirmed."),
    RESTAURANT_NOT_ACCEPTED("The restaurant has not accepted the order yet."),
    KITCHEN_SLOW("The restaurant is taking longer than usual to prepare the food."),
    NO_RIDER_AVAILABLE("The food is ready but no rider has accepted it yet."),
    PICKUP_SLOW("A rider is assigned but has not picked up the food yet."),
    DELIVERY_SLOW("The rider has the food but the trip is taking longer than usual."),
    RIDER_UNREACHABLE("We are not receiving the rider's location right now.");

    private final String explanation;

    DelayReason(String explanation) {
        this.explanation = explanation;
    }

    public String explanation() {
        return explanation;
    }
}
