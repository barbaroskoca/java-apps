package com.barbaroskoca.simplequeryengine.domain;

import com.barbaroskoca.simplequeryengine.core.QueryEngine;
import org.junit.jupiter.api.*;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class UserTest {
    List<User> users = new ArrayList();
    @BeforeEach
    void setup() {
        User user1 = new User("Barbaros", "Koca", LocalDate.of(1990, 5, 12));
        User user2 = new User("Jess", "Chen", LocalDate.of(1985, 1, 2));
        User user3 = new User("Pete", "Smith", LocalDate.of(1987, 1, 2));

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

    // 1. Helper method to generate bulk data
    private List<User> generateRandomUsers(int count) {
        List<User> generated = new ArrayList<>(count);
        Random random = new Random();
        for (int i = 0; i < count; i++) {
            // Create random-ish data to force the sorter to actually work
            String name = "User" + random.nextInt(100000);
            LocalDate dob = LocalDate.of(1950 + random.nextInt(50), 1 + random.nextInt(12), 1 + random.nextInt(28));
            generated.add(new User(name, "Doe", dob));
        }
        return generated;
    }

    @Test
    void benchmarkPerformance() {
        int dataSize = 100_000;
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
}
