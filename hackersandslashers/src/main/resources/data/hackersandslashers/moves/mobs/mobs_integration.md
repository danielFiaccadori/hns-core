# COMO FUNCIONARÁ A INTEGRAÇÃO COM MOBS NO HNSCRIPT

Basicamente, o HnScript servirá como um diretor, trabalhando orquestrando o comportamento de um mob para o ambiente do Hackers 'n slashers. Ele não tem o propósito de substituir completamente a IA dos mobs, mas sim, adicionar comportamentos por cima dos comportamentos existentes

# PROPERTIES

As properties dos mobs serão atributos responsáveis por definir comportamentos padrão base da inteligência artificial deles, e também da capacidade deles durante o combate. O sistema dos mobs é mais amplo em mobs hostis do que mobs neutros (tipo villagers ou outros mobs do tipo)

## Perception

É um conjunto de atributos que serve exclusivamente para definir a percepção de um mob em relação ao ambiente em que ele está. (exclusivamente dedicado ao sistema de stealth do Hackers 'n Slashers)

- visionRange: define o alcance da visão do mob
- visionAngle: define o angulo da visão de um mob

Ambos atributos acima, funcionam de forma conjunta para definir o cone de visão. Um mob com a vision angle 360 e um range de 120, terá o range de visão de 120 blocos a 360 graus, normalmente esse será focado em mobs voadores

- perceptionRange: define o alcance de percepção de um mob à comportamentos que engatilham a percepção de um mob

Esse atributo é relativo à sensibilidade do mob aos gatilhos do sistema de stealth. Poderíamos chamar de audição, porém se fosse, precisaríamos de mais um tipo de atributo, portanto será so esse. Esse não é um atributo angular, mas sim, de área, a percepção de um mob já é representada por um "círculo" que fica ao redor dele, dentro dessa área, ocorre a percepção geral. O perception range é um atributo separado da visão, no entanto. Mobs cegos possuem perceptionRange mas o visionRange com um valor de 0, portanto, aqueles apenas trabalharão com a percepção, por exemplo, o Warden. Já mobs surdos, como o zumbi normal (husk não), possuirão uma visão boa e uma percepção ruim, para o jogador aprender a usar o sistema de stealth.

## 

# COMPONENTES

- 