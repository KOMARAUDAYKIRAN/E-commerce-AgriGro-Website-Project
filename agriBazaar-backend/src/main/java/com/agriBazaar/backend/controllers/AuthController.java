package com.agriBazaar.backend.controllers;

import com.agriBazaar.backend.config.AdminHostPolicy;
import jakarta.servlet.http.HttpServletRequest;
import com.agriBazaar.backend.dto.LoginRequestDto;
import com.agriBazaar.backend.dto.LoginResponseDto;
import com.agriBazaar.backend.dto.SignupRequestDto;
import com.agriBazaar.backend.dto.SignupResponseDto;
import com.agriBazaar.backend.services.AuthService;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final AdminHostPolicy adminHostPolicy;

    @PostMapping("/api/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto loginRequestDto, HttpServletRequest request){
        try{
            LoginResponseDto responseDto=authService.login(loginRequestDto, adminHostPolicy.permitsAdmin(request.getServerName()));
            return new ResponseEntity<>(responseDto,HttpStatus.OK);
        }catch (IllegalArgumentException exception){
            return new ResponseEntity<>(null,HttpStatus.BAD_REQUEST);
        }
    }

    @PostMapping("/api/signup")
    public ResponseEntity<SignupResponseDto> signup(@Valid @RequestBody SignupRequestDto signupRequestDto){
        try{
            SignupResponseDto responseDto=authService.signup(signupRequestDto);
            return new ResponseEntity<>(responseDto,HttpStatus.CREATED);
        }catch (IllegalArgumentException exception){
            return new ResponseEntity<>(null, HttpStatus.BAD_REQUEST);
        }
    }
}
