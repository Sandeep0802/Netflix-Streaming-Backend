package com.sandeep.streamingservice.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class StreamingResponse {

    private String movieId;
    private String streamingURL;  //presigned hls master playlist url
    private String quality;       // available qualities
    private long expiredInMinutes;  //Url expiry time

}
