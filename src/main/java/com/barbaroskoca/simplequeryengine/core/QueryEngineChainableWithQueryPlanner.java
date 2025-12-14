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
import java.util.stream.Stream;

public class QueryEngineChainableWithQueryPlanner<T> {
    private List<T> data;

    private final Map<Object, List<T>> index;

    // Filters: We store all Predicates provided by chained .filter() calls
    private final List<Predicate<T>> filters = new ArrayList<>();

    // Sort: We only need to store the last Comparator provided by .sort()
    private Comparator<T> sortComparator = null;

    public QueryEngineChainableWithQueryPlanner(List<T> data) {
        this.data = new ArrayList<>(data);
        this.index = Collections.emptyMap();;
    }

    public QueryEngineChainableWithQueryPlanner(
            List<T> initialData,
            Function<T, Object> keyExtractor
    ) {
        this.data = new ArrayList<>(initialData);
        this.index = IndexBuilder.buildSimpleIndex(initialData, keyExtractor);
    }

    public QueryEngineChainableWithQueryPlanner<T> filter(Predicate<T> criteria) {
        filters.add(criteria);
        // This will allow another method call.
        return this;
    }

    public QueryEngineChainableWithQueryPlanner<T> sort(Comparator<T> compare) {
        sortComparator = compare;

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
        return executePlannedQuery(page, size);
    }

    public List<T> list() {
        return executePlannedQuery(0, 0); // will point that no pagination is required.
    }

    private List<T> executePlannedQuery(int page, int size) {
        List<T> currentData = this.data;
        Stream<T> dataStream;

        dataStream = this.data.stream();


        // Filters early apply ALL recorded Filters
        // This is done before sorting to minimize the list size.
        for (Predicate<T> filter : this.filters) {
            dataStream = dataStream.filter(filter);
        }

        // Collect the filtered results into a temporary list
        currentData = dataStream.collect(Collectors.toList());


        // Sorting later apply Sorting
        if (this.sortComparator != null) {
            currentData.sort(this.sortComparator);
        }

        // apply pagination if required
        if (page > 0 && size > 0) {
            return currentData.stream()
                    .skip((long) (page - 1) * size)
                    .limit(size)
                    .collect(Collectors.toList());
        }

        return currentData;
    }

}

