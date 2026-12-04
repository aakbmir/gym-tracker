package com.gymtracker.service;

import com.gymtracker.model.*;
import com.gymtracker.repository.DietRepository;
import com.gymtracker.repository.DietRepository.DietBook;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DietService {

    private final DietRepository repo;

    public DietService(DietRepository repo) {
        this.repo = repo;
    }

    public synchronized List<DietItem> plan() {
        return repo.load().plan();
    }

    /** Plan items grouped by meal, meals in the order they first appear in the plan. */
    public synchronized Map<String, List<DietItem>> planByMeal() {
        return repo.load().plan().stream()
                .collect(Collectors.groupingBy(DietItem::meal, LinkedHashMap::new, Collectors.toList()));
    }

    public synchronized DietDay day(LocalDate date) {
        DietBook book = repo.load();
        List<DietLogEntry> eaten = book.log().stream().filter(e -> e.date().equals(date)).toList();
        Set<Integer> taken = eaten.stream().filter(e -> !e.isExtra()).map(DietLogEntry::itemId)
                .collect(Collectors.toSet());
        List<DietLogEntry> extras = eaten.stream().filter(DietLogEntry::isExtra).toList();
        int planned = book.plan().stream().mapToInt(DietItem::calories).sum();
        double plannedProtein = book.plan().stream().mapToDouble(DietItem::protein).sum();
        double plannedCarbs = book.plan().stream().mapToDouble(DietItem::carbs).sum();
        double plannedFat = book.plan().stream().mapToDouble(DietItem::fat).sum();
        return new DietDay(date, taken, eaten, extras, planned, plannedProtein, plannedCarbs, plannedFat);
    }

    public synchronized DietDay setTaken(LocalDate date, int itemId, boolean taken) {
        DietBook book = repo.load();
        book.log().removeIf(e -> e.date().equals(date) && e.itemId() == itemId);
        if (taken) {
            DietItem item = book.plan().stream().filter(i -> i.id() == itemId).findFirst()
                    .orElseThrow(() -> new NotFoundException("No diet item " + itemId));
            book.log().add(new DietLogEntry(date, itemId, item.meal(), item.food(), item.calories(), item.protein(),
                    item.carbs(), item.fat()));
        }
        repo.save(book);
        return day(date);
    }

    public synchronized void addExtra(LocalDate date, String meal, String food, int calories,
                                      double protein, double carbs, double fat) {
        if (food == null || food.isBlank()) throw new IllegalArgumentException("Food name is required");
        DietBook book = repo.load();
        int id = -(book.log().stream().filter(DietLogEntry::isExtra).mapToInt(e -> -e.itemId()).max().orElse(0) + 1);
        book.log().add(new DietLogEntry(date, id, blankTo(meal, "Extra"), food.trim(), calories,
                protein, carbs, fat));
        repo.save(book);
    }

    public synchronized void removeLogEntry(LocalDate date, int itemId) {
        DietBook book = repo.load();
        book.log().removeIf(e -> e.date().equals(date) && e.itemId() == itemId);
        repo.save(book);
    }

    public synchronized Map<LocalDate, Integer> caloriesBetween(LocalDate from, LocalDate to) {
        return repo.load().log().stream()
                .filter(e -> !e.date().isBefore(from) && !e.date().isAfter(to))
                .collect(Collectors.groupingBy(DietLogEntry::date, TreeMap::new,
                        Collectors.summingInt(DietLogEntry::calories)));
    }

    // ---------- plan CRUD ----------

    public synchronized void addItem(DietItemForm form) {
        DietBook book = repo.load();
        int id = book.plan().stream().mapToInt(DietItem::id).max().orElse(0) + 1;
        book.plan().add(toItem(id, form));
        repo.save(book);
    }

    public synchronized void updateItem(int id, DietItemForm form) {
        DietBook book = repo.load();
        book.plan().replaceAll(i -> i.id() == id ? toItem(id, form) : i);
        repo.save(book);
    }

    public synchronized void deleteItem(int id) {
        DietBook book = repo.load();
        book.plan().removeIf(i -> i.id() == id);
        repo.save(book);
    }

    private static DietItem toItem(int id, DietItemForm f) {
        if (f.food() == null || f.food().isBlank()) throw new IllegalArgumentException("Food name is required");
        return new DietItem(id, blankTo(f.meal(), "Other"), f.food().trim(),
                f.quantity() == null ? "" : f.quantity().trim(),
                f.calories() == null ? 0 : f.calories(), nz(f.protein()), nz(f.carbs()), nz(f.fat()));
    }

    private static double nz(Double d) {
        return d == null ? 0 : d;
    }

    private static String blankTo(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.trim();
    }
}
