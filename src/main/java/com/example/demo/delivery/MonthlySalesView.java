package com.example.demo.delivery;

import java.math.BigDecimal;

public record MonthlySalesView(String month, String areaCode, BigDecimal revenue, int orderCount) {
}
