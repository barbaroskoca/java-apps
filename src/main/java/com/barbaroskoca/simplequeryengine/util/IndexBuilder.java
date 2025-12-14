package com.barbaroskoca.simplequeryengine.util;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class IndexBuilder {

    public static <T> Map<Object, List<T>> buildSimpleIndex(List<T> data, Function<T, Object> keyExtractor) {
        return data.stream()
                .collect(Collectors.groupingBy(keyExtractor));
    }
}
