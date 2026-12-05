package com.gymtracker.web;

import com.gymtracker.model.BodyPart;
import com.gymtracker.model.NotFoundException;
import com.gymtracker.model.WeeklySchedule;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Model attributes every page needs (sidebar) and friendly error pages. */
@ControllerAdvice
public class GlobalModel {

    private final com.gymtracker.config.SecurityConfig security;

    public GlobalModel(com.gymtracker.config.SecurityConfig security) {
        this.security = security;
    }

    @ModelAttribute("bodyParts")
    public List<BodyPart> bodyParts() {
        return BodyPart.all();
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ModelAttribute("today")
    public LocalDate today() {
        return LocalDate.now();
    }

    @ModelAttribute("todayPlan")
    public WeeklySchedule.Day todayPlan() {
        return WeeklySchedule.of(LocalDate.now());
    }

    @ModelAttribute("loginEnabled")
    public boolean loginEnabled() {
        return security.loginEnabled();
    }

    @ModelAttribute("week")
    public List<WeeklySchedule.Day> week() {
        return WeeklySchedule.week();
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound(NotFoundException error, Model model) {
        model.addAttribute("message", error.getMessage());
        return "error";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String badRequest(IllegalArgumentException error, Model model) {
        model.addAttribute("message", error.getMessage());
        return "error";
    }
}
