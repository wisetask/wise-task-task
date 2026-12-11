package ru.leti.wise.task.task.validation;

import java.util.regex.Pattern;
import io.grpc.Status;
import lombok.extern.slf4j.Slf4j;
import ru.leti.wise.task.task.repository.ForbiddenWordsRepository;
import ru.leti.wise.task.task.error.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;


@Slf4j
@Component
@RequiredArgsConstructor
public class TaskValidator{
    private final ForbiddenWordsRepository forbiddenWordsRepository;

    public void checkFieldTask(String taskField){
        if (taskField == null || taskField.isBlank()){
            throw new BusinessException(Status.INVALID_ARGUMENT, "Пустые названия или задачи не поддерживаются");
        }
        if (forbiddenWordsRepository.doesMatchAnyWord(taskField)){
            log.warn("Task field uses forbidden words: '{}'", taskField);
            throw new BusinessException(Status.INVALID_ARGUMENT, "Поле названия или описания использует запрещенное слово");
        }
    }
}
