package com.gymtracker.web;

import com.gymtracker.model.MobilityItem;
import com.gymtracker.service.MobilityService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Leg-day warm-up and stretch checklist. */
@Controller
@RequestMapping("/legday")
public class LegDayController {

    private final MobilityService service;

    public LegDayController(MobilityService service) {
        this.service = service;
    }

    @GetMapping
    public String page(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(required = false) String routine, Model model) {
        LocalDate day = date == null ? LocalDate.now() : date;
        String r = routine == null || routine.isBlank() ? service.defaultRoutine(day) : routine;
        Map<String, List<MobilityItem>> checklist = service.checklist(r);
        Set<Integer> done = service.done(day);
        long total = checklist.values().stream().mapToLong(List::size).sum();
        long ticked = checklist.values().stream().flatMap(List::stream).filter(i -> done.contains(i.id())).count();
        model.addAttribute("date", day);
        model.addAttribute("routine", r);
        model.addAttribute("routines", service.routines());
        model.addAttribute("checklist", checklist);
        model.addAttribute("done", done);
        model.addAttribute("total", total);
        model.addAttribute("ticked", ticked);
        return "legday";
    }

    @PostMapping("/toggle")
    @ResponseBody
    public Map<String, Object> toggle(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                      @RequestParam int itemId, @RequestParam boolean done) {
        int[] r = service.setDone(date, itemId, done);
        return Map.of("done", r[0], "total", r[1]);
    }
}
