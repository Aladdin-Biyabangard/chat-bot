package az.ingress.aichatbot.dao.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import static jakarta.persistence.GenerationType.IDENTITY;

@EqualsAndHashCode(of = "id")
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
@Entity
@Table(name = "referal_reward_tiers")
public class ReferalRewardTierEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    /** Bu xal həddinə çatanda (və ya keçəndə) hədiyyə hesab olunur. */
    @Column(nullable = false, unique = true)
    private int pointsThreshold;

    @Column(nullable = false, length = 512)
    private String giftTitle;

    @Column(length = 2048)
    private String giftDescription;

    @Column(length = 500)
    private String coverImage;

    @Column(length = 500)
    private String iconImage;

    /** Siyahıda göstərmə ardıcıllığı (əvvəl kiçik dəyər). */
    @Column(nullable = false)
    @Builder.Default
    private int displayOrder = 0;
}
