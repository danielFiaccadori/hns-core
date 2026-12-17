# COMO FUNCIONARÁ A INTEGRAÇÃO COM MOBS NO HNSCRIPT

Basicamente, o HnScript servirá como um diretor, trabalhando orquestrando o comportamento de um mob para o ambiente do Hackers 'n slashers. Ele não tem o propósito de substituir completamente a IA dos mobs, mas sim, adicionar comportamentos por cima dos comportamentos existentes

Os comportamentos dos mobs são todos definidos a partir de tags pré prontas, chamadas MODIFIERS e BEHAVIORS, cada uma é responsável por uma coisa diferente. Os modifiers determinam atributos de percepção fixos, enquanto os behaviors, adicionam comportamentos.

# MODIFIERS

Primeiro, é importante entender: os mobs possuirão os atributos principais: visionRange, nightSensibility, visionAngle, perceptionRange(depois precisamos mapear todos os atributos presentes no StealthManager), esses atributos são modificáveis a partir do setup desse objeto que estamos construindo, no entanto, se nenhum valor for especificado, eles receberão por padrão 16 blocos de alcance de visão e 90 graus de angulo de visão.

Esses atributos todos devem ser definidos em um arquivo separado para que o jogador ou criador do modpack consiga alterar facilmente os valores base da forma que ele queira, portanto, deveremos disponibilizar um script .hns contendo os valores de sensibilidade de visão e TODOS os parâmetros relacionados à essa parte de percepção, eles não poderão de forma alguma serem acoplados ao código java. Por padrão, os mobs terão 16 de alcance de visão base, e 90 graus de angulo de visão.

*O perceptionRange é relativo ao atributo normal do Minecraft, o follow_range.*

Os modifiers são tags que determinam a forma que um mob percebe o mundo, e basicamente são modificadores pré-prontos sob os valores que temos configurados. Essas tags devem ser previsíveis e simples de entenderem, para facilitar a curva de aprendizado de como determinado mob se comporta, e também, facilitar a manutenção de detereminado comportamento.

Os modifiers de percepção seriam:

BLIND: possui 0 blocos de alcance de visão
NEARSIGHTED: tem 50% de redução no alcance de visão
FARSIGHTED: recebe o dobro do alcance de visão

TUNNEL_VISION: tem 50% de redução no angulo de visão
WIDE_VISION: tem o dobro de angulo de visão
ALL_SEEING: possui 360 graus de angulo de visão

DEAF: possui 0 blocos de alcance de percepção (mantendo apenas a visão)

// Nesse caso, se um mob for blind e deaf, ele não consegue fazer nada, e seria o equivalente à definir o noAi como true, mas mantendo as goals ativas :P

NOCTURNAL: não possui o alcance de visão reduzido no escuro (no caso, o padrão será que o alcance de visão de todos os mobs sejam reduzidos em 50% quando estiver à noite ou no escuro absoluto, mas em ambientes noturnos bem iluminados, eles possuem esse debuff removido). Antes, ele definia a sensibilidade, hoje, ele vai definir o alcance de visão (e a velocidade de detecção continuará igual, detereminada apenas pela distância)

TRUE_VISION: possui o alcance de visão e o angulo de visão relativos à toda a sua área de percepção, e não sofre com modificações de visão (basicamente, o mob será imune a qualquer configuração base aplicada no sistema de stealth, preservando o seu comportamento original)

# BEHAVIORS

Os behaviors, nesse caso, servem como comportamentos adicionais simples (E NÃO GOALS COMPLETAS E COMPLEXAS) que poderão ser adicionados aos mobs. Nesse caso, esse sistema agora deve se adaptar ao sistema de Brain (novo do mine) e ao sistema de Goals, e será centralizado dentro do 