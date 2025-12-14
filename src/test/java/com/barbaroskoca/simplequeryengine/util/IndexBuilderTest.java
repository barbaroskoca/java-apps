package com.barbaroskoca.simplequeryengine.util;

import com.barbaroskoca.simplequeryengine.domain.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class IndexBuilderTest {
    @Test
    void testGroupByName() {
        List<User> users = new ArrayList<>();
        User user1 = new User(1,"Barbaros", "Koca", LocalDate.of(1990, 5, 12));
        User user2 = new User(2,"Jess", "Chen", LocalDate.of(1985, 1, 2));
        User user3 = new User(3, "Pete", "Smith", LocalDate.of(1987, 1, 2));
        User user4 = new User(4, "Pete", "Walsh", LocalDate.of(1987, 1, 2));

        users.add(user1);
        users.add(user2);
        users.add(user3);
        users.add(user4);

        Map<Object, List<User>> indexed = IndexBuilder.buildSimpleIndex(users, User::getFirstname);

        List<User> expectedUsers = indexed.get("Pete");

        assertEquals(2, expectedUsers.size());

        assertEquals(1, indexed.get("Barbaros").size());
    }
}
