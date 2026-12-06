package com.contextflow.ai.repository;

import java.util.UUID;
import lombok.Value;

@Value
public class GenerateSourceTurn {
    UUID id;
    long sequence;
    long revision;
    String text;
}
