package com.sandeep.video_service.controller;


import com.sandeep.video_service.service.VideoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@Slf4j
@RequestMapping("/api/v1/videos")
public class VideoController {

    private final VideoService videoService;

    public VideoController(VideoService videoService) {
        this.videoService = videoService;
    }


    //Upload video file for a movie
    //Accept multipart file upload

    @PostMapping("/upload/{movieId}")
    public ResponseEntity<String> uploadVideo(
            @PathVariable String movieId,@RequestParam MultipartFile file) throws IOException {

        log.info("Video upload request for movie: {}MB",movieId,file.getSize()/1024*1024);

        if(file.isEmpty()){
            return ResponseEntity.badRequest().body("File is Empty");
        }

        String videoKey=videoService.uploadVideo(movieId,file);

        return ResponseEntity.ok(
                "Video uploaded successfully Key: "+videoKey+" Encoding started automatically via kafka");
    }


}
