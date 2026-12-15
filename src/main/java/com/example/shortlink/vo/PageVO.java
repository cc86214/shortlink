package com.example.shortlink.vo;

import java.util.List;

public record PageVO<T>(long total, long page, long size, List<T> records) {
}
