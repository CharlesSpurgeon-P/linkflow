package com.linkflow.exception;

import org.springframework.http.HttpStatus;

public class LinkUnavailableException extends ApiException {

    public LinkUnavailableException(String message) {
        super(HttpStatus.GONE, message);
    }
}
