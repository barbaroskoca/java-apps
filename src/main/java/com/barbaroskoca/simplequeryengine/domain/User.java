package com.barbaroskoca.simplequeryengine.domain;


import java.time.LocalDate;

public class User {
    private String firstname;
    private String lastname;
    private LocalDate dateOfBirth;

    public User(String firstname, String lastname, LocalDate dateOfBirth) {
        this.firstname = firstname;
        this.lastname = lastname;
        this.dateOfBirth = dateOfBirth;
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
