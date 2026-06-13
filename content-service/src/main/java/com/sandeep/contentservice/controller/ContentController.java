package com.sandeep.contentservice.controller;


import com.sandeep.contentservice.dto.MovieRequest;
import com.sandeep.contentservice.dto.MovieResponse;
import com.sandeep.contentservice.model.Genre;
import com.sandeep.contentservice.service.ContentService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/movies")
@Slf4j
public class ContentController {

    private final ContentService contentService;

    public ContentController(ContentService contentService) {
        this.contentService = contentService;
    }

    //Add new movie to catalog
    @PostMapping
    public ResponseEntity<MovieResponse> addMovie(
            @Valid @RequestBody MovieRequest movieRequest){

        return ResponseEntity.status(HttpStatus.CREATED).body(contentService.addMovie(movieRequest));

    }

    //Get All Movies
    @GetMapping
    public ResponseEntity<List<MovieResponse>> getAllMovies(){

        return ResponseEntity.ok(contentService.getAllMovies());

    }

    //Get movies by genre
    @GetMapping("/genre/{genre}")
    public ResponseEntity<List<MovieResponse>> getMoviesByGenre(@PathVariable Genre genre){

        return ResponseEntity.ok(contentService.getMoviesByGenre(genre));

    }

    //Get movies by Id
    @GetMapping("/{movieId}")
    public ResponseEntity<MovieResponse> getMoviesById(@PathVariable String movieId){

        return ResponseEntity.ok(contentService.getMoviesById(movieId));

    }


    //Get movies by Id
    @GetMapping("/search")
    public ResponseEntity<List<MovieResponse>> searchMovies(@RequestParam String title){

        return ResponseEntity.ok(contentService.searchMovies(title));

    }





}
