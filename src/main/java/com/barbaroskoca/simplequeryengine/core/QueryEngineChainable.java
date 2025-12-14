package com.barbaroskoca.simplequeryengine.core;

/*
Build fluent DSL
The key to making a class chainable is to have its methods return the instance of the class itself (this),
rather than the processed data (List<T>).
*/

import com.barbaroskoca.simplequeryengine.util.IndexBuilder;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class QueryEngineChainable<T> {
    private List<T> data;

    private final Map<Object, List<T>> index;

    public QueryEngineChainable(List<T> data) {
        this.data = new ArrayList<>(data);
        this.index = Collections.emptyMap();;
    }

    public QueryEngineChainable(
            List<T> initialData,
            Function<T, Object> keyExtractor
    ) {
        this.data = new ArrayList<>(initialData);
        this.index = IndexBuilder.buildSimpleIndex(initialData, keyExtractor);
    }

    public QueryEngineChainable<T> filter(Predicate<T> criteria) {
        List<T> filtered = this.data.stream()
                .filter(criteria)
                .collect(Collectors.toList());
        this.data = filtered;
        // This will allow another method call.
        return this;
    }

    public QueryEngineChainable<T> sort(Comparator<T> compare) {
        this.data.sort(compare);

        // This will allow another method call.
        return this;
    }

    /**
     * When pagination required toList will provide that solution
     *  @param page int
     *  @param size int
     */
    public List<T> list(int page, int size) {
        // Pagination will be applied
        return this.data.stream()
                .skip((long) (page - 1) * size)
                .limit(size)
                .collect(Collectors.toList());
    }

    public List<T> list() {
        return new ArrayList<>(this.data);
    }

}

