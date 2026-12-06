package com.gymtracker.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Bookmarks of the old page addresses (/today, /diet, /weight, ...) forward to the new ones. */
@Controller
public class OldUrlController {

    @GetMapping("/today")
    public String today(HttpServletRequest request) {
        return to("/workout/today", request);
    }

    @GetMapping("/track")
    public String track(HttpServletRequest request) {
        return to("/workout/log", request);
    }

    @GetMapping("/track/{part}/{id}")
    public String trackExercise(@PathVariable String part, @PathVariable int id, HttpServletRequest request) {
        return to("/workout/log/" + part + "/" + id, request);
    }

    @GetMapping("/workouts")
    public String workouts(HttpServletRequest request) {
        return to("/workout/exercises", request);
    }

    @GetMapping("/workouts/{part}")
    public String workoutsPart(@PathVariable String part, HttpServletRequest request) {
        return to("/workout/exercises/" + part, request);
    }

    @GetMapping("/calendar")
    public String calendar(HttpServletRequest request) {
        return to("/workout/calendar", request);
    }

    @GetMapping("/day/{date}")
    public String day(@PathVariable String date, HttpServletRequest request) {
        return to("/workout/calendar/" + date, request);
    }

    @GetMapping("/diet")
    public String diet(HttpServletRequest request) {
        return to("/diet/today", request);
    }

    @GetMapping("/diet/foods")
    public String foods(HttpServletRequest request) {
        return to("/diet/food-list", request);
    }

    @GetMapping("/weight")
    public String weight(HttpServletRequest request) {
        return to("/body-weight", request);
    }

    private static String to(String path, HttpServletRequest request) {
        String query = request.getQueryString();
        return "redirect:" + path + (query == null ? "" : "?" + query);
    }
}
