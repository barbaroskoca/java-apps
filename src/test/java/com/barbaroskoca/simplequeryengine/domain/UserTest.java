package com.barbaroskoca.simplequeryengine.domain;

import com.barbaroskoca.simplequeryengine.core.QueryEngine;
import com.barbaroskoca.simplequeryengine.core.QueryEngineChainable;
import com.barbaroskoca.simplequeryengine.core.QueryEngineChainableWithQueryPlanner;
import org.junit.jupiter.api.*;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class UserTest {
    List<User> users = new ArrayList();
    @BeforeEach
    void setup() {
        User user1 = new User(1,"Barbaros", "Koca", LocalDate.of(1990, 5, 12));
        User user2 = new User(2,"Jess", "Chen", LocalDate.of(1985, 1, 2));
        User user3 = new User(3, "Pete", "Smith", LocalDate.of(1987, 1, 2));

        this.users.add(user1);
        this.users.add(user2);
        this.users.add(user3);
    }


    @Test
    void testFilterByName() {
        QueryEngine<User> query = new QueryEngine(users);

        List<User> actual = query.filter(u->u.getFirstname().equals("Barbaros"));

        assertEquals("Barbaros", actual.getFirst().getFirstname());
    }

    @Test
    void testSortByDateOfBirth() {
        QueryEngine<User> query = new QueryEngine(users);

        List<User> actual = query.sort((u1, u2) ->u2.getDateOfBirth().compareTo(u1.getDateOfBirth()));

        assertEquals("Barbaros", actual.getFirst().getFirstname());
    }

    @Test
    void testPagination() {
        QueryEngine<User> query = new QueryEngine(users);

        List<User> actual = query.paginate(1, 2);

        assertEquals("Jess", actual.getLast().getFirstname());
    }

    private List<User> generateRandomUsers(int count) {
        List<User> generated = new ArrayList<>(count);
        Random random = new Random();
        for (int i = 0; i < count; i++) {
            // Create random data to force the sorter to actually work
            String name = "User" + random.nextInt(100_000);
            LocalDate dob = LocalDate.of(1950 + random.nextInt(50), 1 + random.nextInt(12), 1 + random.nextInt(28));
            generated.add(new User(i, name, "Koca", dob));
        }
        return generated;
    }

    @Test
    void benchmarkPerformance() {
        int dataSize = 1_000_000;
        List<User> largeList = generateRandomUsers(dataSize);
        QueryEngine<User> engine = new QueryEngine<>(largeList);

        System.out.println("Starting Benchmark");

        long startFilter = System.nanoTime();
        List<User> filtered = engine.filter(u -> u.getFirstname().contains("50"));
        long endFilter = System.nanoTime();

        long durationFilterMs = (endFilter - startFilter) / 1_000_000;
        System.out.println("Filtering took: " + durationFilterMs + " ms. (Found: " + filtered.size() + ")");

        long startSort = System.nanoTime();
        engine.sort((u1, u2) -> u2.getDateOfBirth().compareTo(u1.getDateOfBirth()));
        long endSort = System.nanoTime();

        long durationSortMs = (endSort - startSort) / 1_000_000;
        System.out.println("Sorting took: " + durationSortMs + " ms");
    }

    @Test
    void benchmarkPerformanceWithIndex() {
        int dataSize = 1_000_000;
        List<User> largeList = generateRandomUsers(dataSize);
        QueryEngineChainable<User> engine = new QueryEngineChainable<>(largeList, User::getFirstname);

        System.out.println("Starting benchmark with index");

        long startFilter = System.nanoTime();
        engine.filter(u -> u.getFirstname().contains("50"));
        long endFilter = System.nanoTime();

        long durationFilterMs = (endFilter - startFilter) / 1_000_000;
        System.out.println("Filtering with index: " + durationFilterMs + " ms");

        long startSort = System.nanoTime();
        engine.sort((u1, u2) -> u2.getDateOfBirth().compareTo(u1.getDateOfBirth()));
        long endSort = System.nanoTime();

        long durationSortMs = (endSort - startSort) / 1_000_000;
        System.out.println("Sorting with index: " + durationSortMs + " ms");

        long startList = System.nanoTime();
        List<User> list = engine.list();
        long endList = System.nanoTime();

        long durationListMs = (endList - startList) / 1_000_000;
        System.out.println("List with index took: " + durationListMs + " ms. (Found: " + list.size() + ")");
    }

    @Test
    void benchmarkPerformanceWithIndexWithQueryPlanner() {
        int dataSize = 1_000_000;
        List<User> largeList = generateRandomUsers(dataSize);
        QueryEngineChainableWithQueryPlanner<User> engine = new QueryEngineChainableWithQueryPlanner<>(largeList, User::getFirstname);

        System.out.println("Starting benchmark with index  with query planner took");

        long startSort = System.nanoTime();
        engine.sort((u1, u2) -> u2.getDateOfBirth().compareTo(u1.getDateOfBirth()));
        long endSort = System.nanoTime();

        long durationSortMs = (endSort - startSort) / 1_000_000;
        System.out.println("Sorting with index took  with query planner took: " + durationSortMs + " ms");

        long startFilter = System.nanoTime();
        engine.filter(u -> u.getFirstname().contains("50"));
        long endFilter = System.nanoTime();

        long durationFilterMs = (endFilter - startFilter) / 1_000_000;
        System.out.println("Filtering with index took  with query planner took: " + durationFilterMs + " ms.");


        long startList = System.nanoTime();
        List<User> list = engine.list();
        long endList = System.nanoTime();

        long durationListMs = (endList - startList) / 1_000_000;
        System.out.println("List with index took  with query planner took: " + durationListMs + " ms. (Found: " + list.size() + ")");
    }
}
