package com.postponementsystem.mvc;

import org.junit.runner.Description;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

/** Prints one line per Selenium test so long UI runs are not silent. */
public class UiProgressListener extends RunListener {

    @Override
    public void testStarted(Description description) {
        System.err.println("[UI] START " + description.getDisplayName());
    }

    @Override
    public void testFinished(Description description) {
        System.err.println("[UI] DONE  " + description.getDisplayName());
    }

    @Override
    public void testFailure(Failure failure) {
        System.err.println("[UI] FAIL  " + failure.getDescription().getDisplayName() + " -> " + failure.getMessage());
    }
}
