package com.gymtracker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** At startup: moves a diet plan of combined items to one food per row ({@link DietService#upgradePlan()}). */
@Component
public class DietPlanUpgrade {

    private static final Logger log = LoggerFactory.getLogger(DietPlanUpgrade.class);

    private final DietService diet;

    public DietPlanUpgrade(DietService diet) {
        this.diet = diet;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void upgrade() {
        int changed = diet.upgradePlan();
        if (changed > 0) log.info("Diet plan: {} items moved to one food per row / meal with a time", changed);
    }
}
