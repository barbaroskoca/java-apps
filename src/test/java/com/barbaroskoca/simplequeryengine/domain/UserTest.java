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
}
