package com.sandeep.contentservice.model;

//Tracks the video processing life cycle
//Flow: PENDING -> UPLOADED -> ENCODING -> ENCODED -> READY -> FAILED

public enum VideoStatus {
    PENDING,  // movie added but not uploaded yet
    UPLOADED, // raw video uploaded  to s3
    ENCODING, // FFmpeg is encoding the video
    ENCODED,  // Encoding complete
    READY,    // HLS playlist ready  - can be streamed
    FAILED   // Encoding failed
}
