package com.futbol5.training.service.impl;

import com.futbol5.training.dto.request.PlayerTrainingDTO;
import com.futbol5.training.dto.request.TrainingRequestDTO;
import com.futbol5.training.dto.response.PlayerResultDTO;
import com.futbol5.training.dto.response.StarterPlayerDTO;
import com.futbol5.training.dto.response.StarterTeamResponseDTO;
import com.futbol5.training.dto.response.TrainingResponseDTO;
import com.futbol5.training.entity.Player;
import com.futbol5.training.entity.PlayerSessionResult;
import com.futbol5.training.entity.TrainingSession;
import com.futbol5.training.repository.PlayerRepository;
import com.futbol5.training.repository.PlayerSessionResultRepository;
import com.futbol5.training.repository.TrainingSessionRepository;
import com.futbol5.training.service.TrainingService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrainingServiceImpl implements TrainingService {

    private static final double SHOT_POWER_WEIGHT = 0.20;
    private static final double SPEED_WEIGHT      = 0.30;
    private static final double PASSES_WEIGHT     = 0.50;
    private static final int    REQUIRED_SESSIONS = 3;

    @Value("${team.starters-count:5}")
    private int startersCount;

    private final PlayerRepository              playerRepository;
    private final TrainingSessionRepository     sessionRepository;
    private final PlayerSessionResultRepository resultRepository;


    @Override
    @Transactional
    public TrainingResponseDTO saveTrainingSession(TrainingRequestDTO request) {

        if (sessionRepository.findByWeekNumberAndSessionNumber(
                request.getWeekNumber(), request.getSessionNumber()).isPresent()) {
            throw new IllegalStateException(
                String.format("El entrenamiento #%d de la semana %d ya fue registrado.",
                    request.getSessionNumber(), request.getWeekNumber()));
        }

        TrainingSession session = sessionRepository.save(
            TrainingSession.builder()
                .weekNumber(request.getWeekNumber())
                .sessionNumber(request.getSessionNumber())
                .build()
        );

        List<PlayerResultDTO> results = processPlayerResults(request.getPlayerResults(), session);

        long completedSessions = sessionRepository.countByWeekNumber(request.getWeekNumber());

        return TrainingResponseDTO.builder()
                .message(String.format(
                        "Entrenamiento #%d de la semana %d registrado exitosamente.",
                        request.getSessionNumber(), request.getWeekNumber()))
                .weekNumber(request.getWeekNumber())
                .sessionNumber(request.getSessionNumber())
                .completedSessions((int) completedSessions)
                .requiredSessions(REQUIRED_SESSIONS)
                .results(results)
                .build();
    }


    @Override
    @Transactional(readOnly = true)
    public StarterTeamResponseDTO getStarterTeam(Integer weekNumber) {

        long completedSessions = sessionRepository.countByWeekNumber(weekNumber);

        if (completedSessions < REQUIRED_SESSIONS) {
            return StarterTeamResponseDTO.builder()
                    .message(String.format(
                            "No hay suficiente información. Se han completado %d de %d entrenamientos requeridos.",
                            completedSessions, REQUIRED_SESSIONS))
                    .weekNumber(weekNumber)
                    .completedSessions((int) completedSessions)
                    .requiredSessions(REQUIRED_SESSIONS)
                    .build();
        }

        List<PlayerSessionResult> allResults =
                resultRepository.findAllByWeekNumberWithPlayer(weekNumber);

        Map<String, Double> averageByPlayer = allResults.stream()
                .collect(Collectors.groupingBy(
                        r -> r.getPlayer().getName(),
                        Collectors.averagingDouble(PlayerSessionResult::getCalculatedScore)
                ));

        if (averageByPlayer.size() < startersCount) {
            throw new IllegalArgumentException(String.format(
                    "No hay suficientes jugadores registrados. Se necesitan al menos %d, se encontraron %d.",
                    startersCount, averageByPlayer.size()));
        }

        AtomicInteger rankCounter = new AtomicInteger(1);

        List<StarterPlayerDTO> starters = averageByPlayer.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(startersCount)
                .map(entry -> StarterPlayerDTO.builder()
                        .rank(rankCounter.getAndIncrement())
                        .playerName(entry.getKey())
                        .averageScore(round(entry.getValue(), 2))
                        .build())
                .collect(Collectors.toList());

        return StarterTeamResponseDTO.builder()
                .message(String.format("Equipo titular de la semana %d generado exitosamente.", weekNumber))
                .weekNumber(weekNumber)
                .completedSessions(REQUIRED_SESSIONS)
                .requiredSessions(REQUIRED_SESSIONS)
                .starterTeam(starters)
                .build();
    }


    private List<PlayerResultDTO> processPlayerResults(List<PlayerTrainingDTO> playerDtos,
                                                       TrainingSession session) {
        List<PlayerResultDTO> results = new ArrayList<>();

        for (PlayerTrainingDTO dto : playerDtos) {
            Player player = findOrCreatePlayer(dto.getPlayerName());
            double score   = calculateScore(dto.getShotPower(), dto.getSpeed(), dto.getEffectivePasses());
            double rounded = round(score, 1);

            resultRepository.save(PlayerSessionResult.builder()
                    .player(player)
                    .session(session)
                    .shotPower(dto.getShotPower())
                    .speed(dto.getSpeed())
                    .effectivePasses(dto.getEffectivePasses())
                    .calculatedScore(rounded)
                    .build());

            results.add(PlayerResultDTO.builder()
                    .playerName(player.getName())
                    .shotPower(dto.getShotPower())
                    .speed(dto.getSpeed())
                    .effectivePasses(dto.getEffectivePasses())
                    .calculatedScore(rounded)
                    .build());
        }

        return results;
    }

    private Player findOrCreatePlayer(String name) {
        return playerRepository.findByName(name)
                .orElseGet(() -> playerRepository.save(Player.builder().name(name).build()));
    }


    double calculateScore(Double shotPower, Double speed, Integer effectivePasses) {
        return (shotPower * SHOT_POWER_WEIGHT)
             + (speed     * SPEED_WEIGHT)
             + (effectivePasses * PASSES_WEIGHT);
    }

    private double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }
}
