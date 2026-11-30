package com.cyberleek.frontend.model;

public class SessionManager {
    private static final SessionManager INSTANCE = new SessionManager();

    private User currentUser;
    private Reservation activeReservation;

    private SessionManager() {}

    public static SessionManager getInstance() {
        return INSTANCE;
    }

    public User getCurrentUser() { return currentUser; }
    public void setCurrentUser(User currentUser) { this.currentUser = currentUser; }

    public Reservation getActiveReservation() { return activeReservation; }
    public void setActiveReservation(Reservation activeReservation) { this.activeReservation = activeReservation; }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public boolean hasRole(String role) {
        return currentUser != null && role.equals(currentUser.getRole());
    }

    public void clear() {
        this.currentUser = null;
        this.activeReservation = null;
    }
}
