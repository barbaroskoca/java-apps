package com.barbaroskoca.simplequeryengine.core;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class QueryEngine<T> {
    private final List<T> data;

    public QueryEngine(List<T> data) {
        this.data = new ArrayList<>(data);
    }

    public List<T> filter(Predicate<T> criteria) {
        return this.data.stream()
                .filter(criteria)
                .collect(Collectors.toList());
    }

    public List<T> sort(Comparator<T> compare) {
        return this.data.stream()
                .sorted(compare)
                .collect(Collectors.toList());
    }

    public List<T> paginate(int page, int size) {
        return this.data.stream()
                .skip((long) (page - 1) * size)
                .limit(size)
                .collect(Collectors.toList());
    }

}
