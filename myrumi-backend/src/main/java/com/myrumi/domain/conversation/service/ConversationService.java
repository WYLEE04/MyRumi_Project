package com.myrumi.domain.conversation.service;

import com.myrumi.common.exception.CustomException;
import com.myrumi.domain.alert.entity.Alert;
import com.myrumi.domain.alert.service.AlertService;
import com.myrumi.domain.conversation.entity.Conversation;
import com.myrumi.domain.conversation.entity.Message;
import com.myrumi.domain.conversation.repository.ConversationRepository;
import com.myrumi.domain.conversation.repository.MessageRepository;
import com.myrumi.domain.schedule.service.ScheduleService;
import com.myrumi.domain.user.entity.User;
import com.myrumi.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConversationService {
    
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;    
    private final AlertService alertService;
    private final ScheduleService scheduleService;
    private final WebClient webClient = WebClient.create("http://localhost:8000"); // FastAPI 서버
    
    /**
     * 대화 생성
     */
    @Transactional
    public Conversation createConversation(Long userId, String title, Conversation.ConversationType type) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> CustomException.notFound("사용자를 찾을 수 없습니다."));
        
        Conversation conversation = Conversation.builder()
                .user(user)
                .title(title)
                .type(type)
                .lastMessageAt(LocalDateTime.now())
                .build();
        
        return conversationRepository.save(conversation);
    }
    
    /**
     * 메시지 추가
     */
    @Transactional
    public Message addMessage(Long conversationId, Message.MessageRole role, String content, 
                              Message.MessageType messageType) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> CustomException.notFound("대화를 찾을 수 없습니다."));
        
        Message message = Message.builder()
                .conversation(conversation)
                .role(role)
                .content(content)
                .messageType(messageType)
                .build();
        
        conversation.addMessage(message);
        
        return messageRepository.save(message);
    }
    
    /**
     * 음성 메시지 추가
     */
    @Transactional
    public Message addVoiceMessage(Long conversationId, Message.MessageRole role, 
                                   String content, String audioUrl, Integer audioDuration) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> CustomException.notFound("대화를 찾을 수 없습니다."));
        
        Message message = Message.builder()
                .conversation(conversation)
                .role(role)
                .content(content)
                .messageType(Message.MessageType.VOICE)
                .audioUrl(audioUrl)
                .audioDuration(audioDuration)
                .build();
        
        conversation.addMessage(message);
        
        return messageRepository.save(message);
    }
    
    /**
     * 사용자의 대화 목록 조회
     */
    public List<Conversation> getUserConversations(Long userId) {
        return conversationRepository.findByUserIdOrderByLastMessageAtDesc(userId);
    }
    
    /**
     * 대화의 메시지 목록 조회 (페이징)
     */
    public Page<Message> getConversationMessages(Long conversationId, Pageable pageable) {
        return messageRepository.findByConversationIdOrderByCreatedAtDesc(conversationId, pageable);
    }
    
    /**
     * 대화 조회
     */
    public Conversation getConversation(Long conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> CustomException.notFound("대화를 찾을 수 없습니다."));
    }
    
    /**
     * 대화 삭제
     */
    @Transactional
    public void deleteConversation(Long conversationId) {
        conversationRepository.deleteById(conversationId);
    }
    
    /**
     * 메시지에 감정 분석 결과 업데이트
     */
    @Transactional
    public void updateMessageEmotion(Long messageId, String emotion, Double score) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> CustomException.notFound("메시지를 찾을 수 없습니다."));
        
        message.setDetectedEmotion(emotion);
        message.setEmotionScore(score);
    }

    @Transactional
    public Message processMessageWithAI(Long conversationId, String userContent, String currentEmotion, Double emotionScore) {
        
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> CustomException.notFound("대화를 찾을 수 없습니다."));

        // 1. 사용자 메시지 DB에 먼저 저장
        Message userMessage = Message.builder()
                .conversation(conversation)
                .role(Message.MessageRole.USER)
                .content(userContent)
                .messageType(Message.MessageType.TEXT)
                .detectedEmotion(currentEmotion)
                .emotionScore(emotionScore)
                .build();
        conversation.addMessage(userMessage);
        messageRepository.save(userMessage);

        // 2. 과거 대화 기록(Memory) 추출 - 최근 6개만 슬라이딩 윈도우 방식으로 가져옴
        List<Map<String, String>> chatHistory = conversation.getMessages().stream()
                .skip(Math.max(0, conversation.getMessages().size() - 6)) 
                .map(msg -> Map.of(
                        "role", msg.getRole().name().toLowerCase(),
                        "content", msg.getContent()
                ))
                .collect(Collectors.toList());

        // 3. 오늘의 일정 컨텍스트 가져오기 (ScheduleService 활용)
        String scheduleContext = scheduleService.getTodayScheduleContextForAI(conversation.getUser().getId());

        // 4. FastAPI(AI 서버)로 쏠 데이터 조립
        Map<String, Object> aiRequest = Map.of(
                "user_message", userContent,
                "vision_emotion", currentEmotion != null ? currentEmotion : "Neutral",
                "chat_history", chatHistory,
                "today_schedule_context", scheduleContext
        );

        // 5. FastAPI 서버로 HTTP POST 비동기 요청 전송
        Map<String, Object> aiResponse = webClient.post()
                .uri("/api/chat")
                .bodyValue(aiRequest)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        String aiReplyContent = (String) aiResponse.get("response");

        // 6. AI 답변 DB 저장
        Message aiMessage = Message.builder()
                .conversation(conversation)
                .role(Message.MessageRole.ASSISTANT)
                .content(aiReplyContent)
                .messageType(Message.MessageType.TEXT)
                .build();
        conversation.addMessage(aiMessage);
        
        // 7. 감정 기반 자동 알림(Alert) 
        if (currentEmotion != null && emotionScore != null && emotionScore > 0.8) {
            if (currentEmotion.equals("SAD") || currentEmotion.equals("ANXIOUS") || currentEmotion.equals("ANGRY")) {
                alertService.createAlert(
                        conversation.getUser().getId(),
                        Alert.AlertType.EMOTION_DETECTED,
                        "⚠️ 위험 감정 감지 알림",
                        "사용자와의 대화 중 지속적인 " + currentEmotion + " 상태가 감지되었습니다. 확인이 필요합니다.",
                        Alert.Severity.CRITICAL
                );
            }
        }

        return messageRepository.save(aiMessage);
    }
}