package com.e_commerce.eCommerce.dto.request;
import lombok.*;

@AllArgsConstructor
@Builder
@Getter
@Setter
public class InitiateResponse {
    private String uploadId;
    private String objectKey;
    private long partSize;
    private int totalParts;
}