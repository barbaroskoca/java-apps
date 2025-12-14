package com.barbaroskoca.simplequeryengine.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class QueryEngineChainableWithQueryPlannerTest {

    @Test
    void testFullChainOperation() {
        List<Integer> data = new ArrayList<>();
        data.add(10);
        data.add(5);
        data.add(20);
        data.add(3);
        data.add(15);

        QueryEngineChainableWithQueryPlanner<Integer> query = new QueryEngineChainableWithQueryPlanner(data);

        // Filter (n > 5) -> Sort (Descending) -> Paginate (Page 1, Size 2)
        // Expected intermediate data: [10, 20, 15]
        // Expected sorted data: [20, 15, 10]
        // Expected final result (Page 1, Size 2): [20, 15]

        List<Integer> result = query
                .sort((a, b) -> b - a)
                .filter(n -> n > 5)
                .list(1, 2);

        assertEquals(2, result.size());
        assertEquals(20, result.get(0));
        assertEquals(15, result.get(1));
    }
}
