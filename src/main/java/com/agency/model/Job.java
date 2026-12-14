package com.agency.model;
public class Job {
    public int id;
    public int clientId;
    public Integer translatorId;
    public String title;
    public String sourceLang;
    public String targetLang;
    public int wordCount;
    public double ratePerWord;
    public double amount;
    public String status;
    public String dueDate;
    public String notes;
    public String createdAt;
    // joined
    public String clientName;
    public String clientCompany;
    public String translatorName;
    public String translatorLanguages;
}
