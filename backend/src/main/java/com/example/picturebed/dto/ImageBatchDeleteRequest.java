package com.example.picturebed.dto;

import java.util.List;

public record ImageBatchDeleteRequest(List<Long> ids) {
}
