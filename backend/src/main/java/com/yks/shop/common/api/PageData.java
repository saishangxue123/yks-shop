package com.yks.shop.common.api;

import lombok.Data;
import org.springframework.data.domain.Page;

import java.util.ArrayList;
import java.util.List;

@Data
public class PageData<T> {

    private List<T> list;
    private long total;
    private int page;
    private int size;

    public static <T> PageData<T> of(Page<?> page, List<T> list) {
        PageData<T> data = new PageData<>();
        data.list = list;
        data.total = page.getTotalElements();
        data.page = page.getNumber() + 1;
        data.size = page.getSize();
        return data;
    }

    public static <T> PageData<T> slice(List<T> all, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int from = Math.min((safePage - 1) * safeSize, all.size());
        int to = Math.min(from + safeSize, all.size());
        PageData<T> data = new PageData<>();
        data.list = new ArrayList<>(all.subList(from, to));
        data.total = all.size();
        data.page = safePage;
        data.size = safeSize;
        return data;
    }
}
