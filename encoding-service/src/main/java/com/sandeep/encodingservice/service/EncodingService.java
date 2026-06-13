package com.sandeep.encodingservice.service;


import com.sandeep.encodingservice.event.VideoEncodedEvent;
import com.sandeep.encodingservice.event.VideoUploadedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectAclRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

@Service
@Slf4j
public class EncodingService {

    private final S3Client s3Client;
    private final KafkaTemplate<String, VideoEncodedEvent> kafkaTemplate;


    public EncodingService(S3Client s3Client, KafkaTemplate<String, VideoEncodedEvent> kafkaTemplate) {
        this.s3Client = s3Client;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    @Value("${ffmpeg.path}")
    private String ffmpegPath;

    @Value("${encoding.base-path}")
    private String basePath;

    private static final String VIDEO_ENCODED_TOPIC="video.encoded";

    //video qualities to encode
    //Format: resolution, bitrate, height

    private static final List<int[]> VIDEO_QUALITIES= Arrays.asList(
            new int[]{1920,5000,1080}, //1080 -5000k bitrate
            new int[]{1280,2800,720},  //720 -2800k bitrate
            new int[]{854,1200,480},   //480 -1200k bitrate
            new int[]{640,800,360}    //360 -800k bitrate
    );

    //Main encoding pipeline

    //Steps:
    // 1. Download raw video from s3.
    // 2. Encode to multiple qualities using FFmpeg.
    // 3. Generate HLS playlist (.m3u8) for each quality.
    // 4. Create master playlist.(that contain info about all encoding videos)
    // 5. Upload all encoded files back to s3.
    // 6. Publish VideoEncoded event to kafka.

    public void encodeVideo(VideoUploadedEvent event) {

        log.info("Starting encoding platform for movie: {}", event.getMovieId());

        //create a unique path for a movie
        String jobPath = basePath + "/" + event.getMovieId();

        try {
            //create temp directories
            Files.createDirectories(Paths.get(jobPath));
            Files.createDirectories(Paths.get(jobPath + "/encoded"));

            //step 1: Download raw videos from s3
            String localVideoPath = jobPath + "/raw_video.mp4";
            downloadFromS3(event.getVideoKey(), localVideoPath);
            log.info("Raw Video Downloaded to: {}", localVideoPath);

            //step 2 & 3 : Encode to multiple qualities + generate HLS

            for (int[] qualities : VIDEO_QUALITIES) {
                int width = qualities[0];
                int bitrate = qualities[1];
                int height = qualities[2];

                String qualityDir = jobPath + "/encoded/" + height + "p";
                Files.createDirectories(Paths.get(qualityDir));

                encodeToHLS(localVideoPath, qualityDir, width, height, bitrate);
                log.info("Enocoded {}p successfully", height);
            }

            //step 4: Generate master playlist
            String masterPlaylistPath = jobPath + "/encoded/master.m3u8";
            generateMasterPlaylist(masterPlaylistPath);
            log.info("Master Playlsit generated");

            //step 5: Upload all resource file to s3
            String encodedPrefix = "encoded/" + event.getMovieId() + "/";
            uploadEncodedFileToS3(jobPath + "/encoded", encodedPrefix);
            log.info("All encoded files uploaded to S3");

            //step 5: Publish VideoEncodedEvent to kafka
            String masterPlaylistKey = encodedPrefix + "master.m3u8";
            String hlsUrl = "https://" + bucketName + ".s3.amazonaws.com/" + masterPlaylistKey;

            VideoEncodedEvent enocodedEvent = new VideoEncodedEvent(
                    event.getMovieId(),
                    hlsUrl,
                    masterPlaylistKey,
                    true,
                    null
            );

            kafkaTemplate.send(VIDEO_ENCODED_TOPIC, event.getMovieId(), enocodedEvent);
            log.info("VideoEncodedEvent published for movie: {}", event.getMovieId());

        } catch (Exception e) {
            log.error("Enoding failed for movie: {} - {} ", event.getMovieId(), e.getMessage());

            //publish failure event
            VideoEncodedEvent failureEvent = new VideoEncodedEvent(
                    event.getMovieId(),
                    null,
                    null,
                    false,
                    e.getMessage()
            );

            kafkaTemplate.send(VIDEO_ENCODED_TOPIC, event.getMovieId(), failureEvent);

        } finally {
            //cleanup temp files
            cleanupTempFiles(jobPath);
        }
    }


    //Download file from S3 to local path
   private void downloadFromS3(
           String s3key,
           String destinationPath) {

       GetObjectRequest request =
               GetObjectRequest.builder()
                       .bucket(bucketName)
                       .key(s3key)
                       .build();

       s3Client.getObject(
               request,
               Paths.get(destinationPath)
       );
   }

   //Encode vidoe to Hls Using FFmpeg
    //FFmpeg command created:
    // -Multiple .ts segment files (10 seconds each)
    // - A .m3u8plylist file for this quality

    private void encodeToHLS(
            String inputVideoPath, String outputDir, int width, int height, int bitrate
      ) throws IOException, InterruptedException {

        String playlistPath=outputDir+ "/playlist.m3u8";
        String segmentPattern=outputDir+ "/segment_%03d.ts";

        // FFmpeg command for HLS Video generation

        List<String> command = Arrays.asList(

                // FFmpeg executable
                ffmpegPath,

                // Input video file
                "-i", inputVideoPath,

                // Scale video to target resolution
                "-vf", "scale=" + width + ":" + height,

                // Video codec
                "-c:v", "libx264",

                // Video bitrate
                "-b:v", bitrate + "k",

                // Audio codec
                "-c:a", "aac",

                // Audio bitrate
                "-b:a", "128k",

                // Output format
                "-f", "hls",

                // Segment duration (10 sec)
                "-hls_time", "10",

                // Keep all segments
                "-hls_list_size", "0",

                // Segment filename pattern
                "-hls_segment_filename",
                segmentPattern,

                // Output playlist
                playlistPath
        );


        ProcessBuilder processBuilder=new ProcessBuilder(command);
        processBuilder.redirectErrorStream(true);
        processBuilder.inheritIO();
        Process process= processBuilder.start();

        int exitCode=process.waitFor();

        if(exitCode !=0){
            throw new RuntimeException("FFmpeg encoding failed with exit code: "+ exitCode);
        }
    }


    //Generate master HLS playlist that referneces all quality playlist
    //This is the file that video player download first
    private void generateMasterPlaylist(
            String masterPlaylistPath
    ) throws IOException {

        StringBuilder playlist = new StringBuilder();

        //Add each quality to master playlist

        playlist.append("#EXTM3U\n");
        playlist.append("#EXT-X-VERSION:3\n\n");

        for (int[] quality : VIDEO_QUALITIES) {

            int width = quality[0];
            int bitrate = quality[1];
            int height = quality[2];

            playlist.append(
                    String.format(
                            "#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%dx%d,CODECS=\"avc1.4d401f,mp4a.40.2\"\n",
                            bitrate * 1000,
                            width,
                            height
                    )
            );

            playlist.append(height)
                    .append("p/playlist.m3u8\n");
        }

        Files.writeString(
                Paths.get(masterPlaylistPath),
                playlist.toString()
        );
    }

  //Uplaod all encoded files from local directory back to s3
    private void uploadEncodedFileToS3(String localDir, String s3Prefix) throws IOException {

         File directory=new File(localDir);

         uploadDirectoryToS3(directory,localDir,s3Prefix);
    }

    public void uploadDirectoryToS3(File dir,String baseDir, String s3Prefix) throws IOException{

        File[] files = dir.listFiles();

        if (files == null) {
            return;
        }

        for(File file : files){

            if(file.isDirectory()){
                uploadDirectoryToS3(file,baseDir,s3Prefix);
            }

            else{
                String relativePath=file.getAbsolutePath()
                        .substring(baseDir.length()+1)
                        .replace("\\" ,"/");

                String s3key=s3Prefix+relativePath;

                String contentType=file.getName().endsWith(".m3u8")
                        ? "application/x-mpegURL" : "video/MP2T";


                PutObjectRequest putObjectRequest= PutObjectRequest.builder()
                        .bucket(bucketName)
                        .key(s3key)
                        .contentType(contentType)
                        .build();

                s3Client.putObject(putObjectRequest, RequestBody.fromFile(file));
                log.debug("Uploaded: {}",s3key);
            }
        }

    }

    //Clean up temp files after encoding
    private void cleanupTempFiles(String jobPath) {

        try {

            Path dirPath=Paths.get(jobPath);

            if(Files.exists(dirPath)){
                Files.walk(dirPath)
                        .sorted(java.util.Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);


                log.info("Temp files cleaned up for job: {}",jobPath);
            }

        }
        catch (IOException e){
            log.warn("Failed to clean temp files: {} ",e.getMessage());
        }
    }
}
