"""
AI 微服务自测脚本
=================

用途：不依赖 Java 后端，单独验证 Python 服务两个接口是否正常。
用法：python test_api.py        （服务需先启动在 8000 端口）

为什么要有这个脚本：
  三端联调时如果 AI 全错，很难判断是"Java 传参错了"还是"Python 逻辑错了"，
  有了它就能先隔离验证 —— 这是排查问题的基本功。
"""

import json
import urllib.request

BASE = "http://localhost:8000"


def post(path: str, data: dict) -> dict:
    req = urllib.request.Request(
        BASE + path,
        data=json.dumps(data).encode("utf-8"),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.load(resp)


def get(path: str) -> dict:
    with urllib.request.urlopen(BASE + path, timeout=10) as resp:
        return json.load(resp)


def main() -> None:
    print("=" * 60)
    print("智康云 AI 微服务自测")
    print("=" * 60)

    # 1. 健康检查
    h = get("/ai/health")
    print(f"\n[1/3] 健康检查：{h['status']}，模式={h['mode']}，大模型可用={h['llmAvailable']}")

    # 2. 套餐推荐（45 岁久坐研发经理）
    r = post("/ai/recommend", {
        "empName": "张伟",
        "age": 45,
        "gender": "男",
        "position": "研发部经理",
        "workType": "久坐",
        "packages": [
            {"packageCode": "PKG001", "packageName": "基础入职体检套餐",
             "suitableGender": "通用", "ageMin": 18, "ageMax": 45, "price": 199},
            {"packageCode": "PKG004", "packageName": "中年深度筛查套餐",
             "suitableGender": "通用", "ageMin": 40, "ageMax": 55, "price": 699},
            {"packageCode": "PKG005", "packageName": "中老年心脑血管套餐",
             "suitableGender": "通用", "ageMin": 50, "ageMax": 80, "price": 999},
            {"packageCode": "PKG007", "packageName": "久坐办公族套餐",
             "suitableGender": "通用", "ageMin": 25, "ageMax": 55, "price": 599},
        ],
    })
    print(f"\n[2/3] 套餐推荐：{r['conclusion']}（来源 {r['source']}，耗时 {r['costMs']}ms）")
    print(f"      理由：{r['reason'][:80]}")

    # 3. 报告解读
    r2 = post("/ai/interpret", {
        "reportNo": "TEST001",
        "empName": "张伟",
        "age": 45,
        "gender": "男",
        "abnormalCount": 3,
        "items": [
            {"itemName": "体质指数", "category": "一般检查", "unit": "kg/m2",
             "resultValue": 27.3, "status": "偏高", "refMin": 18.5, "refMax": 23.9},
            {"itemName": "收缩压", "category": "一般检查", "unit": "mmHg",
             "resultValue": 145, "status": "偏高", "refMin": 90, "refMax": 139},
            {"itemName": "甘油三酯", "category": "生化", "unit": "mmol/L",
             "resultValue": 2.41, "status": "偏高", "refMin": 0.45, "refMax": 1.69},
            {"itemName": "血红蛋白", "category": "血常规", "unit": "g/L",
             "resultValue": 148, "status": "正常", "refMin": 130, "refMax": 175},
        ],
    })
    print(f"\n[3/3] 报告解读：来源 {r2['source']}，耗时 {r2['costMs']}ms")
    print(f"      总体：{r2['summary'][:100]}")
    for d in r2["details"]:
        print(f"      · {d['itemName']}（{d['status']}）→ {d['action'][:40]}")

    print("\n" + "=" * 60)
    print("自测完成")
    print("=" * 60)


if __name__ == "__main__":
    main()
