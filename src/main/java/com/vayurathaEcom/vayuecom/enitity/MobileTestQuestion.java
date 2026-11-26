package com.vayurathaEcom.vayuecom.enitity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "mobile_test_question",indexes = @Index(columnList = "test_id"))
public class MobileTestQuestion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "test_id",nullable = false)
    private MobileTest test;

    @Column(nullable = false,length = 3000)
    private String question;

    @Column(nullable = false,length = 500)
    private String optionA;

    @Column(nullable = false,length = 500)
    private String optionB;

    @Column(nullable = false,length = 500)
    private String optionC;

    @Column(nullable = false,length = 500)
    private String optionD;

    @Column(nullable = false,length = 1)
    private String correctAnswer;

    @Column(length = 100)
    private String category;

    @Column(length = 50)
    private String difficulty;

}
