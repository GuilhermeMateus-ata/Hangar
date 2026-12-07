package br.com.fatecaracatuba.hangar.model;

public final class LoginResult {
    private final boolean success;
    private final long userId;
    private final String name;
    private final String profile;
    private final String message;
    private final boolean mfaRequired;
    private final long tokenVersion;

    private LoginResult(
            boolean success,
            long userId,
            String name,
            String profile,
            String message,
            boolean mfaRequired,
            long tokenVersion
    ) {
        this.success = success;
        this.userId = userId;
        this.name = name;
        this.profile = profile;
        this.message = message;
        this.mfaRequired = mfaRequired;
        this.tokenVersion = tokenVersion;
    }

    public static LoginResult success(long id, String name, String profile, boolean mfaPending, long tokenVersion) {
        return new LoginResult(true, id, name, profile, "Login efetuado com sucesso", mfaPending, tokenVersion);
    }

    public static LoginResult failure(String message) {
        return new LoginResult(false, -1, null, null, message, false, -1);
    }

    public boolean isSuccess() {
        return success;
    }

    public long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getProfile() {
        return profile;
    }

    public String getMessage() {
        return message;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }

    public boolean isMfaRequired() {
        return mfaRequired;
    }
}
