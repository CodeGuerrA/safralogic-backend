package com.safralogic.backend.modules.ai.infrastructure.agent.tools.weather;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration.FarmNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.weather.application.facade.WeatherAssistantAccess;
import com.safralogic.backend.modules.weather.domain.dto.OperationWeatherView;

import lombok.RequiredArgsConstructor;

/**
 * Clima pelo chat: risco de uma operação numa data e previsão da fazenda. Só leitura. O texto vem pronto do servidor
 * ({@code returnDirect}), então o modelo não reescreve nem transforma "sem previsão" em "sem risco".
 */
@Component
@RequiredArgsConstructor
public class WeatherTools {

    private final ToolCallEventBus toolCallEventBus;
    private final FieldNameResolver fieldNameResolver;
    private final FarmNameResolver farmNameResolver;
    private final WeatherAssistantAccess weather;

    @Tool(description = """
            Assesses the weather risk of doing a field operation (spraying, planting, harvesting...) on a given date
            in a field (talhão), using the forecast of its farm and the agronomic rules of the operation type
            (wind drift, rain washing the product, wet grain). Read-only.
            Use for: "posso pulverizar amanhã no Talhão Norte?", "como está o tempo para colher na sexta?".
            The date must be a future or current day inside the forecast window (about 16 days) as yyyy-MM-dd; if the
            user said "amanhã" or "sexta", resolve it with today's date first.
            Follow-ups keep the context: "e se fosse pulverizar?", "e no sábado?", "e no outro talhão?" reuse the
            field, the date and the type of the previous weather answer in this conversation, changing only what the
            person changed. Pass the field the person said now or, in a follow-up, the field of that previous answer;
            omit it only when neither exists (the tool then shows the fields as buttons). Never ask for the field or
            the date in text: call this tool.
            The answer goes straight to the user: do not rewrite it, and never say an operation is safe on your own.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String assessOperationWeatherRisk(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1': the one the user said now or, in a follow-up, the one of the previous weather answer. Omit only when neither exists.") String fieldName,
            @ToolParam(description = "The operation type: PLANTING, SPRAYING, FERTILIZING, HARVESTING, LIMING or OTHER.") OperationType type,
            @ToolParam(description = "The date of the operation as yyyy-MM-dd.") String date,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // returnDirect manda a mensagem da exceção crua ao chat: qualquer falha vira uma frase segura.
        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.ASSESS_OPERATION_WEATHER_RISK,
                    call -> assess(call, requestId, userId, fieldName, type, date));
        } catch (Exception e) {
            return UserFacingError.of("Erro ao consultar o clima", e);
        }
    }

    private String assess(ToolCalls.Call call, String requestId, String userId, String fieldName,
            OperationType type, String date) {
        LocalDate day;
        try {
            day = LocalDate.parse(date == null ? "" : date.strip());
        } catch (DateTimeParseException e) {
            return call.fail("Informe a data da operação no formato AAAA-MM-DD.");
        }
        FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
        if (!resolution.found()) {
            Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                    resolution.message(), label -> "Ver o risco climático de " + type.getDescription().toLowerCase(Locale.ROOT)
                            + " " + Choices.ref("no talhão", label) + " em " + date);
            return resolution.candidates().isEmpty() ? SeasonResultFormatter.plain(resolution.message())
                    : "Qual talhão você quer? Escolha uma das opções.";
        }
        Field field = resolution.field();
        // A fachada confere o dono do talhão antes de qualquer consulta.
        OperationWeatherView assessment = weather.assessOperation(field.getId(), type, day, userId);
        return WeatherReplyFormatter.risk(assessment, type, field.getIdentification(), day);
    }

    @Tool(description = """
            Shows the daily forecast (up to 7 days: min/max temperature, rain, chance of rain, wind) of a farm (fazenda).
            Read-only. Use for: "como vai ser o tempo na Fazenda Boa Vista?", "vai chover esta semana na fazenda X?".
            Pass the farm name (omit it when the user did not say: the tool shows the farms as buttons).
            For "can I do operation X on day Y" use assessOperationWeatherRisk instead.
            The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String getFarmForecast(
            @ToolParam(required = false, description = "The name of the farm. Omit when the user did not say.") String farmName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.GET_FARM_FORECAST,
                    call -> forecast(call, requestId, userId, farmName));
        } catch (Exception e) {
            return UserFacingError.of("Erro ao consultar a previsão", e);
        }
    }

    private String forecast(ToolCalls.Call call, String requestId, String userId, String farmName) {
        FarmNameResolver.Resolution resolution = farmNameResolver.resolve(userId, farmName);
        if (!resolution.found()) {
            Choices.offerLabels(toolCallEventBus, requestId, call, "fazenda", farmName, resolution.candidates(),
                    resolution.message(), label -> "Ver a previsão do tempo " + Choices.ref("da fazenda", label));
            return resolution.candidates().isEmpty() ? SeasonResultFormatter.plain(resolution.message())
                    : "Qual fazenda você quer? Escolha uma das opções.";
        }
        Farm farm = resolution.farm();
        return WeatherReplyFormatter.forecast(weather.farmForecast(farm.getId(), userId), farm.getName());
    }
}
