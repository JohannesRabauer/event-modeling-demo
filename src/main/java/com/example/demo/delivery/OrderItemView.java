package com.example.demo.delivery;

import java.math.BigDecimal;

public record OrderItemView(String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
}
