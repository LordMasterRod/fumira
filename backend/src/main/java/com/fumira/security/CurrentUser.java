package com.fumira.security;

public record CurrentUser(Long id, String email, String firstName, String lastName, String phone, String role) {}
