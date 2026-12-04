package cn.star.retroiris.sodium.upload.estimation;

public interface UploadResourceBudget {
    boolean isAvailable();

    void consume(long duration, long size);
}
