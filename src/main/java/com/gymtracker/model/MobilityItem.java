package com.gymtracker.model;

/** One warm-up or flexibility item of a leg-day routine ("Routines" sheet). */
public record MobilityItem(int id, String routine, String phase, String name, String dose, String notes) {
}
