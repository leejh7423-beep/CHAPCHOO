//package com.ljh.formydog
//
//
//fun main() {
//
//    val dogName = "바둑이"
//    val dogAge = 5
//    var dogWeight = 7.2 //var은 변경 가능한 값
//    val isVaccinated = true
//    val walkDistance = 2.5
//    val walkGoal = 3.0
//
//    println("강아지 이름: $dogName")
//    println("강아지 나이: $dogAge")
//    println("강아지 몸무게: $dogWeight")
//    println("예방접종 여부: $isVaccinated")
//
//    dogWeight = 5.0
//
//    println("변경된 몸무게: $dogWeight")
//
//    // 산책 목표 달성 여부 확인
//    if (walkDistance >= walkGoal) {
//        println("$dogName 산책 목표 달성!")
//    } else {
//        println("$dogName 산책 목표 미달성!")
//    }
//    //몸무게에 따라 분류
//    if (dogWeight < 10) {
//        println("소형견")
//    } else if (dogWeight < 25) {
//        println("중형견")
//    } else {
//        println("대형견")
//    }
//
//    // 일주일 산책 기록
//    for (day in 1..7) {
//        println("${day}일차 산책 기록")
//    }
//}
package com.ljh.formydog

// 강아지 클래스
class Dog(
    val name: String,
    val age: Int,
    var weight: Double
) {

    // 강아지 정보 출력 함수
    fun showProfile() {
        println("강아지 이름: $name")
        println("강아지 나이: $age")
        println("강아지 몸무게: $weight kg")
    }

    // 몸무게 변경 함수
    fun changeWeight(newWeight: Double) {
        weight = newWeight
        println("몸무게가 변경되었습니다.")
    }
}

fun main() {

    // 강아지 객체 생성
    val dog1 = Dog("초코", 3, 4.5)

    // 프로필 출력
    dog1.showProfile()

    // 몸무게 변경
    dog1.changeWeight(5.0)

    // 변경된 프로필 출력
    dog1.showProfile()
}
