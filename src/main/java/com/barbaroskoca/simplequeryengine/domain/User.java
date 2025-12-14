package com.barbaroskoca.simplequeryengine.domain;


import java.time.LocalDate;

public class User {
    private int id;
    private String firstname;
    private String lastname;
    private LocalDate dateOfBirth;

    public User(int id,String firstname, String lastname, LocalDate dateOfBirth) {
        this.id = id;
        this.firstname = firstname;
        this.lastname = lastname;
        this.dateOfBirth = dateOfBirth;
    }
    public int getId() {
        return this.id;
    }

    public String getFirstname() {
        return this.firstname;
    }

    public String getLastname() {
        return this.lastname;
    }

    public LocalDate getDateOfBirth() {
        return this.dateOfBirth;
    }
}
