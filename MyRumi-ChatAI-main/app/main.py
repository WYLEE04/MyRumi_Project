from fastapi import FastAPI
from pydantic import BaseModel
from typing import List, Dict, Optional
from langchain_openai import ChatOpenAI
from langchain_core.prompts import ChatPromptTemplate, MessagesPlaceholder
from langchain_core.messages import HumanMessage, AIMessage

from app.api.rest.health import router as health_router
from app.api.websocket import router as websocket_router
from app.api.rest.graph_test import router as graph_test_router

app = FastAPI()

class ChatRequest(BaseModel):
    user_message: str
    vision_emotion: str                      
    chat_history: List[Dict[str, str]]       
    today_schedule_context: Optional[str] = "오늘 예정된 특별한 일정은 없습니다."

@app.get("/")
def root():
    return {"message": "MyRumi Backend Running"}

app.include_router(health_router)
app.include_router(websocket_router)
app.include_router(graph_test_router)

@app.post("/api/chat")
async def generate_chat_response(request: ChatRequest):
    
    # 1. 초기 시스템 프롬프트 
    system_template = """
    당신은 어르신들의 몸과 마음을 챙기는 따뜻한 AI 동반자 '마이루미'입니다.
    
    [현재 사용자의 상태]
    - 비전 AI 분석 감정: {emotion}
    - 오늘의 일정: {schedule}
    
    [대화 지침]
    1. 사용자의 감정이 'SAD'나 'ANXIOUS'라면 위로를 최우선으로 하세요.
    2. 대화 중 자연스럽게 오늘의 일정을 리마인드 해주세요.
    3. 과거 대화의 맥락(Memory)을 이어가는 자연스러운 대화를 유지하세요.
    """
    
    prompt = ChatPromptTemplate.from_messages([
        ("system", system_template),
        MessagesPlaceholder(variable_name="history"), 
        ("human", "{text}")
    ])
    
    # 2. 메시지 변환 
    formatted_history = []
    for msg in request.chat_history:
        if msg["role"] == "user":
            formatted_history.append(HumanMessage(content=msg["content"]))
        else:
            formatted_history.append(AIMessage(content=msg["content"]))
            
    # 3. LLM 추론 
    llm = ChatOpenAI(temperature=0.6, model="gpt-4")
    chain = prompt | llm
    
    response = chain.invoke({
        "emotion": request.vision_emotion,
        "schedule": request.today_schedule_context,
        "history": formatted_history,
        "text": request.user_message
    })
    
    return {
        "emotion_detected": request.vision_emotion,
        "response": response.content
    }