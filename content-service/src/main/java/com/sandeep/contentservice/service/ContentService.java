package com.sandeep.contentservice.service;

import com.sandeep.contentservice.dto.MovieRequest;
import com.sandeep.contentservice.dto.MovieResponse;
import com.sandeep.contentservice.model.Genre;
import com.sandeep.contentservice.model.Movie;
import com.sandeep.contentservice.model.VideoStatus;
import com.sandeep.contentservice.repository.MovieRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;


@Service
@Slf4j
public class ContentService {


    public final MovieRepository movieRepository;

    public ContentService(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    //Add a new movie to the catalog
    //movie is not uploaded yet at this stage

    public MovieResponse addMovie(MovieRequest movieRequest) {

        log.info("Adding new movie: {}",movieRequest.getTitle());
        Movie movie=new Movie();

        movie.setTitle(movieRequest.getTitle());
        movie.setDescription(movieRequest.getDescription());
        movie.setGenre(movieRequest.getGenre());
        movie.setDirector(movieRequest.getDirector());
        movie.setCast(movieRequest.getCast());
        movie.setReleaseYear(movieRequest.getReleaseYear());
        movie.setRating(movieRequest.getRating());
        movie.setThumbnailUrl(movieRequest.getThumbnailUrl());
        movie.setDurationInMinutes(movieRequest.getDurationInMinutes());
        movie.setVideoStatus(VideoStatus.PENDING);

        Movie savedMovie= movieRepository.save(movie);
        log.info("Movie added with ID: {}",savedMovie.getId());

        return mapToResponse(savedMovie);

    }

    public List<MovieResponse> getAllMovies() {

        return movieRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<MovieResponse> getMoviesByGenre(Genre genre) {

        return movieRepository.findByGenre(genre)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public MovieResponse getMoviesById(String movieId) {

        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new RuntimeException("Movie not found with ID: " + movieId));

        return mapToResponse(movie);
    }

    public List<MovieResponse> searchMovies(String title) {

        return movieRepository.findByTitleContainingIgnoreCase(title)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }


    //this method is called by video service after uploading the movie in s3 bucket
    //video service call this method and update videoKey with s3 uploaded key
    public void updateVideokey(String movieId,String videoKey){

        log.info("Updating Video key for movie: {}",movieId);
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new RuntimeException("Movie not found with ID: " + movieId));

        movie.setVideoKey(videoKey);
        movie.setVideoStatus(VideoStatus.UPLOADED);

        movieRepository.save(movie);
    }

    //this method is called by encoding service after encoding the movie in various resolutions
    //encoding service call this method and update hlsUrl that is used to stream video
    public void updateHlskey(String movieId,String hlsUrl){

        log.info("Updating Hls Url for movie: {}",movieId);
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new RuntimeException("Movie not found with ID: " + movieId));

        movie.setHlsUrl(hlsUrl);
        movie.setVideoStatus(VideoStatus.READY);

        movieRepository.save(movie);

        log.info("Movie is ready for streaming : {}",movieId);
    }


    public void updateVideoStatus(String movieId,VideoStatus videoStatus){
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new RuntimeException("Movie not found with ID: " + movieId));

         movie.setVideoStatus(videoStatus);
         movieRepository.save(movie);
    }



    private MovieResponse mapToResponse(Movie movie) {

        MovieResponse movieResponse = new MovieResponse();

        movieResponse.setId(movie.getId());
        movieResponse.setTitle(movie.getTitle());
        movieResponse.setDescription(movie.getDescription());
        movieResponse.setGenre(movie.getGenre());

        movieResponse.setDirector(movie.getDirector());
        movieResponse.setCast(movie.getCast());
        movieResponse.setReleaseYear(movie.getReleaseYear());

        movieResponse.setRating(movie.getRating());
        movieResponse.setThumbnailUrl(movie.getThumbnailUrl());
        movieResponse.setDurationInMinutes(movie.getDurationInMinutes());

        movieResponse.setVideoKey(movie.getVideoKey());
        movieResponse.setHlsUrl(movie.getHlsUrl());

        movieResponse.setVideoStatus(movie.getVideoStatus());

        movieResponse.setCreatedAt(movie.getCreatedAt());
        movieResponse.setUpdatedAt(movie.getUpdatedAt());

        return movieResponse;
    }
}
