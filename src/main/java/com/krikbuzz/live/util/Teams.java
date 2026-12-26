package com.krikbuzz.live.util;

import java.util.List;

/** Fictional squads for the demo match. */
public final class Teams {
    private Teams() {}

    public static final String A = "Bengaluru Blazers";
    public static final String B = "Mumbai Mariners";

    public static final List<String> SQUAD_A = List.of("Arjun Rao", "Vikram Shetty", "Rohan Iyer", "Karan Bhat",
            "Dev Menon", "Sameer Kulkarni", "Nikhil Gowda", "Aditya Hegde", "Pranav Nair", "Harsh Patil", "Yash Reddy");
    public static final List<String> SQUAD_B = List.of("Ishaan Mehta", "Rahul Sawant", "Aman Joshi", "Kabir Shah",
            "Varun Naik", "Sahil More", "Tanmay Rane", "Om Pawar", "Ritesh Jadhav", "Manav Desai", "Neel Kadam");
}
