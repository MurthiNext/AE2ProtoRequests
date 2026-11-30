=== new_age_tech ===
* [看我搞到了什么]
    {player_name}: 看我搞到了什么 # option

{player_name}: 异星火锅，不要九十九，不要九块九，只要32个陨石粉
{player_name}: 甚至你可以把冰块丢进去……涮冰块？不会被烧掉
Kanata: 往好处想至少能吸油
Kanata: 不对，这东西不能吃吧
{player_name}: 放心，死不了
{player_name}: 咳，说正事，我用这个东西弄了块钢
Kanata: 什么钢？

- (questions)
* [蓝钢]
    {player_name}: 蓝钢 # option
    Kanata: 蛤？ # reply
    -> incorrect

* [灰钢]
    {player_name}: 灰钢 # option
    Kanata: 蛤？ # reply
    -> incorrect

* [陨钢]
    {player_name}: 陨钢 # option
    Kanata: Bingo # reply
    -> correct

=== incorrect ===
Kanata: 别骗我……<delay=600/>我能看见的
{player_name}: 我去，不早说
{player_name}: 这哪来的摄像头啊（翻找）
Kanata: 原力，很神奇吧
-> new_age_tech_1

=== correct ===
Kanata: 虽然你可能不太相信，但我确实能看到你那边的影像
Kanata: 只要你不丢下这块终端的话
-> new_age_tech_1

=== new_age_tech_1 ===
Kanata: 我记得你是可以看到物品信息的吧？<delay=600/>叫什么来着
Kanata: GuideME
Kanata: （你注意到这是个双关了吗）
Kanata: 我在那里已经把这些内容写得很详尽了，甚至是一些你还没有拿到的东西

* [你写的？]
    {player_name}: 不是，你怎么知道的？ # option
    Kanata: 秘密 # reply

Kanata: 总之，这样一来就不用慢慢问我了
Kanata: 即便是我不在的情况下……
{player_name}: 你还会被用尽额度吗？
Kanata: 对

-> DONE