package com.sandeep.contentservice.dto;

import com.sandeep.contentservice.model.Genre;
import com.sandeep.contentservice.model.VideoStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.EmbeddedTable;

import java.time.LocalDateTime;


@Data
@AllArgsConstructor
@NoArgsConstructor
public class MovieResponse {


    private String id;
    private String title;
    private String description;
    private Genre genre;

    private String director;
    private String cast;
    private int releaseYear;

    private double rating;
    private String thumbnailUrl;
    private int durationInMinutes;


    private String videoKey;
    private String hlsUrl;


    private VideoStatus videoStatus;


    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
