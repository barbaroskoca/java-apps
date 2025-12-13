package com.barbaroskoca.simplequeryengine.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class QueryEngineTest {
    @Test
    void testFilteringSimpleDataType() {
        List<Integer> data = new ArrayList<>();
        data.add(1);
        data.add(2);
        data.add(5);

        QueryEngine<Integer> query = new QueryEngine(data);

        List<Integer> result = query.filter(n -> n < 4);

        assertEquals(2, result.size());
    }

    @Test
    void testSortingSimpleDataType() {
        List<Integer> data = new ArrayList<>();
        data.add(1);
        data.add(2);
        data.add(5);

        QueryEngine<Integer> query = new QueryEngine(data);

        List<Integer> result = query.sort((a, b) -> b - a);

        assertEquals(5, result.getFirst());
    }

    @Test
    void testPaginationSimpleDataType() {
        List<Integer> data = new ArrayList<>();
        data.add(1);
        data.add(2);
        data.add(3);
        data.add(5);

        QueryEngine<Integer> query = new QueryEngine(data);

        List<Integer> result = query.paginate(2,2);

        assertEquals(5, result.getLast());
    }

}
