package com.example.demo.delivery;

public record DeliveryEfficiencyView(String orderId, String driverName, String areaCode, long minutesToDeliver) {
}
