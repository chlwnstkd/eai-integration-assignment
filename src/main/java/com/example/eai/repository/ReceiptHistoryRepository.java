package com.example.eai.repository;

import com.example.eai.model.ReceiptTransferHistory;
import com.example.eai.model.ReceiptTransferStatus;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.nio.file.DirectoryStream;

public class ReceiptHistoryRepository {

    private final Path directory;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    public ReceiptHistoryRepository(
            Path rootDirectory,
            String applicantKey
    ) {

        Objects.requireNonNull(rootDirectory);

        if (applicantKey == null
                || applicantKey.isBlank()) {

            throw new IllegalArgumentException(
                    "Applicant key is required."
            );
        }

        this.directory =
                rootDirectory.resolve(
                        hashApplicantKey(applicantKey)
                );
    }

    public synchronized Optional<ReceiptTransferHistory>
    findByOrderId(String orderId)
            throws IOException {

        Path historyPath =
                resolveHistoryPath(orderId);

        byte[] content;

        try {

            content =
                    Files.readAllBytes(historyPath);

        } catch (NoSuchFileException e) {

            return Optional.empty();
        }

        ReceiptTransferHistory history =
                objectMapper.readValue(
                        content,
                        ReceiptTransferHistory.class
                );

        if (history == null
                || !orderId.equals(history.orderId())) {

            throw new IOException(
                    "Receipt history order ID mismatch."
            );
        }

        return Optional.of(history);
    }

    public synchronized void save(
            ReceiptTransferHistory history
    ) throws IOException {

        Objects.requireNonNull(history);

        Path target =
                resolveHistoryPath(history.orderId());

        Optional<ReceiptTransferHistory> previous =
                findByOrderId(history.orderId());

        validateTransition(
                previous,
                history.status()
        );

        Files.createDirectories(directory);

        byte[] content =
                objectMapper
                        .writerWithDefaultPrettyPrinter()
                        .writeValueAsBytes(history);

        Path temporaryFile =
                Files.createTempFile(
                        directory,
                        history.orderId() + "-",
                        ".tmp"
                );

        try {

            try (FileChannel channel =
                         FileChannel.open(
                                 temporaryFile,
                                 StandardOpenOption.WRITE,
                                 StandardOpenOption.TRUNCATE_EXISTING
                         )) {

                ByteBuffer buffer =
                        ByteBuffer.wrap(content);

                while (buffer.hasRemaining()) {

                    channel.write(buffer);
                }

                channel.force(true);
            }

            Files.move(
                    temporaryFile,
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
            );

        } finally {

            Files.deleteIfExists(temporaryFile);
        }
    }

    public synchronized void holdLegacyOrder(
            String orderId
    ) throws IOException {

        Optional<ReceiptTransferHistory> existing =
                findByOrderId(orderId);

        if (existing.isPresent()) {

            return;
        }

        save(
                ReceiptTransferHistory.create(
                        orderId,
                        ReceiptTransferStatus.UNCERTAIN,
                        "LEGACY_TRANSFER_UNVERIFIED"
                )
        );
    }

    private void validateTransition(
            Optional<ReceiptTransferHistory> previous,
            ReceiptTransferStatus next
    ) {

        if (previous.isEmpty()) {

            if (next == ReceiptTransferStatus.IN_PROGRESS
                    || next == ReceiptTransferStatus.UNCERTAIN) {

                return;
            }

            throw new IllegalStateException(
                    "Invalid initial transfer status."
            );
        }

        ReceiptTransferStatus current =
                previous.get().status();

        boolean valid =
                current == next

                        || (current
                        == ReceiptTransferStatus.IN_PROGRESS
                        && (next
                        == ReceiptTransferStatus.CONFIRMED
                        || next
                        == ReceiptTransferStatus.UNCERTAIN))

                        || (current
                        == ReceiptTransferStatus.CONFIRMED
                        && next
                        == ReceiptTransferStatus.COMPLETED);

        if (!valid) {

            throw new IllegalStateException(
                    "Invalid receipt history transition."
            );
        }
    }

    private Path resolveHistoryPath(
            String orderId
    ) {

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid order ID."
            );
        }

        return directory.resolve(
                orderId + ".json"
        );
    }

    private static String hashApplicantKey(
            String applicantKey
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hash =
                    digest.digest(
                            applicantKey.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat.of()
                    .formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 is not available.",
                    e
            );
        }
    }
    public synchronized List<ReceiptTransferHistory>
    findAll() throws IOException {

        List<ReceiptTransferHistory> histories =
                new ArrayList<>();

        try (DirectoryStream<Path> files =
                     Files.newDirectoryStream(
                             directory,
                             "*.json"
                     )) {

            for (Path file : files) {

                String fileName =
                        file.getFileName().toString();

                if (!fileName.matches(
                        "[A-Z][0-9]{3}\\.json"
                )) {

                    continue;
                }

                String orderId =
                        fileName.substring(0, 4);

                ReceiptTransferHistory history =
                        findByOrderId(orderId)
                                .orElseThrow(() ->
                                        new IOException(
                                                "Receipt history disappeared."
                                        )
                                );

                histories.add(history);
            }

        } catch (NoSuchFileException e) {

            if (Files.notExists(directory)) {

                return List.of();
            }

            throw e;
        }

        return histories.stream()
                .sorted(
                        Comparator.comparing(
                                ReceiptTransferHistory::orderId
                        )
                )
                .toList();
    }
}