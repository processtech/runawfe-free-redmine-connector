package ru.runa.wfe.redmine;


@SuppressWarnings("serial")
public class UncheckedRedmineException extends RuntimeException {

    public UncheckedRedmineException(String message) {
        super(message);
    }

    public UncheckedRedmineException(Throwable cause) {
        super(cause);
    }

    public UncheckedRedmineException(String message, Throwable cause) {
        super(message, cause);
    }
}
