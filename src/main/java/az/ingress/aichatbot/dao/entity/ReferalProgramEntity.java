package az.ingress.aichatbot.dao.entity;

import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.FetchType.EAGER;

@EqualsAndHashCode(of = "id")
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
@Entity
@Table(name = "referal_programs")
public class ReferalProgramEntity {

    @Id
    private String id;

    private String highlight;

    private String title;

    private String subtitle;

    private int progressCurrent;

    private double eachProgress;

    private String progressHint;

    @Enumerated(STRING)
    private EntityStatus status;

    @ElementCollection(fetch = EAGER)
    @Builder.Default
    private List<String> badges = new ArrayList<>();
}
