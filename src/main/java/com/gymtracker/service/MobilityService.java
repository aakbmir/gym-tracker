package com.gymtracker.service;

import com.gymtracker.model.MobilityItem;
import com.gymtracker.repository.MobilityRepository;
import com.gymtracker.repository.MobilityRepository.Book;
import com.gymtracker.repository.MobilityRepository.Done;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Leg-day warm-up and flexibility checklists, ticked per day. */
@Service
public class MobilityService {

    private final MobilityRepository repo;

    public MobilityService(MobilityRepository repo) {
        this.repo = repo;
    }

    /** Routine names in file order, e.g. [Legs A, Legs B]. */
    public synchronized List<String> routines() {
        return repo.load().items().stream().map(MobilityItem::routine).distinct().toList();
    }

    /** Tuesday is Legs A, Friday is Legs B; other days default to the first routine. */
    public synchronized String defaultRoutine(LocalDate date) {
        List<String> all = routines();
        if (all.isEmpty()) return "";
        if (date.getDayOfWeek() == DayOfWeek.FRIDAY && all.size() > 1) return all.get(1);
        return all.get(0);
    }

    /** Phase (Warm-up, Flexibility) -> items of the routine, in file order. */
    public synchronized Map<String, List<MobilityItem>> checklist(String routine) {
        return repo.load().items().stream().filter(i -> i.routine().equalsIgnoreCase(routine))
                .collect(Collectors.groupingBy(MobilityItem::phase, LinkedHashMap::new, Collectors.toList()));
    }

    public synchronized Set<Integer> done(LocalDate date) {
        return repo.load().log().stream().filter(d -> d.date().equals(date)).map(Done::itemId)
                .collect(Collectors.toSet());
    }

    /** @return {done, total} for the item's routine on that date */
    public synchronized int[] setDone(LocalDate date, int itemId, boolean done) {
        Book book = repo.load();
        MobilityItem item = book.items().stream().filter(i -> i.id() == itemId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No checklist item " + itemId));
        book.log().removeIf(d -> d.date().equals(date) && d.itemId() == itemId);
        if (done) book.log().add(new Done(date, itemId, item.routine(), item.name()));
        repo.save(book);
        Set<Integer> ids = book.items().stream().filter(i -> i.routine().equals(item.routine()))
                .map(MobilityItem::id).collect(Collectors.toSet());
        int count = (int) book.log().stream().filter(d -> d.date().equals(date) && ids.contains(d.itemId())).count();
        return new int[]{count, ids.size()};
    }
}
