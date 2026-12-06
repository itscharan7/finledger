package com.finledger.service;

import com.finledger.dto.request.LoginRequest;
import com.finledger.dto.request.RegisterRequest;
import com.finledger.dto.response.AuthResponse;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
}
