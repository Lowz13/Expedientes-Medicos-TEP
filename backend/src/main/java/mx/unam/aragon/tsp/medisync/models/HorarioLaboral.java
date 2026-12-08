package mx.unam.aragon.tsp.medisync.models;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonCreator;

public record HorarioLaboral(Dia dia, String horaInicio, String horaFin) {

    public enum Dia {
        LUNES, MARTES, MIERCOLES, JUEVES, VIERNES, SABADO, DOMINGO;

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Dia desdeJson(String dia) {
            return Dia.valueOf(dia);
        }

        public static Dia de(DayOfWeek dia) {
            return values()[dia.getValue() - 1];
        }
    }

    private static final String HORA = "(?:[01][0-9]|2[0-3]):[0-5][0-9]";
    private static final Pattern FORMATO_HORA = Pattern.compile(HORA);
    private static final Pattern FORMATO_ANTERIOR =
            Pattern.compile("([A-Z]+)\\s+(" + HORA + ")\\s*[-–]\\s*(" + HORA + ")");

    public HorarioLaboral {
        if (dia == null || horaInicio == null || horaFin == null
                || !FORMATO_HORA.matcher(horaInicio).matches()
                || !FORMATO_HORA.matcher(horaFin).matches()
                || horaInicio.compareTo(horaFin) >= 0) {
            throw new IllegalArgumentException("Cada intervalo debe tener un día válido y horas HH:mm con inicio anterior al fin");
        }
    }

    public static List<HorarioLaboral> ordenarYValidar(List<HorarioLaboral> horarios) {
        if (horarios.stream().anyMatch(horario -> horario == null)) {
            throw new IllegalArgumentException("Los intervalos laborales no pueden estar vacíos");
        }
        List<HorarioLaboral> ordenados = horarios.stream()
                .sorted(Comparator.comparing(HorarioLaboral::dia).thenComparing(HorarioLaboral::horaInicio))
                .toList();
        for (int i = 1; i < ordenados.size(); i++) {
            HorarioLaboral anterior = ordenados.get(i - 1);
            HorarioLaboral actual = ordenados.get(i);
            if (anterior.dia == actual.dia && anterior.horaFin.compareTo(actual.horaInicio) > 0) {
                throw new IllegalArgumentException("Hay intervalos laborales superpuestos el " + actual.dia);
            }
        }
        return ordenados;
    }

    public static List<HorarioLaboral> convertir(List<String> horarios) {
        if (horarios == null || horarios.isEmpty()) return List.of();

        List<HorarioLaboral> convertidos = new ArrayList<>();
        for (String texto : horarios) {
            if (texto == null) throw new IllegalArgumentException("Hay un horario anterior vacío");
            String normalizado = Normalizer.normalize(texto.strip(), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
            var intervalo = FORMATO_ANTERIOR.matcher(normalizado);
            if (!intervalo.matches()) {
                throw new IllegalArgumentException("Usa el formato «Lunes 09:00-14:00» o configura los intervalos semanales");
            }
            Dia dia;
            try {
                dia = Dia.valueOf(intervalo.group(1));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("El horario anterior contiene un día inválido", e);
            }
            convertidos.add(new HorarioLaboral(dia, intervalo.group(2), intervalo.group(3)));
        }
        return ordenarYValidar(convertidos);
    }

    public static boolean contiene(List<HorarioLaboral> jornada, LocalDateTime inicio, LocalDateTime fin) {
        if (!inicio.toLocalDate().equals(fin.toLocalDate())) return false;
        Dia dia = Dia.de(inicio.getDayOfWeek());
        return jornada.stream().anyMatch(intervalo -> intervalo.dia == dia
                && !inicio.toLocalTime().isBefore(LocalTime.parse(intervalo.horaInicio))
                && !fin.toLocalTime().isAfter(LocalTime.parse(intervalo.horaFin)));
    }
}
