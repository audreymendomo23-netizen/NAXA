# Remise physique après changement de session

Le composant Web de référence `CaisseRetraitsMarketplace.tsx` vérifie que le poste remettant a une session active ; il ne transmet pas la session d’encaissement à l’ancienne transition `set_reservation_status`. La vente peut donc avoir été réglée dans une session clôturée du même site.

Le nouveau RPC vérifie séparément la vente POS historique et la session réellement ouverte du caissier qui remet, au sein de la même pharmacie. Ni la session de la vente, ni les règlements, ni le stock ne sont modifiés ; la trace unique contient la session effective de remise. Une fermeture concurrente de cette session de remise interdit la remise si elle obtient le verrou en premier. Une caisse d’une autre pharmacie ou la session d’un autre compte ne peut pas remettre. La transition historique n’est ni élargie ni réécrite par ce correctif ; le Web Caisse et Android suivent le nouveau RPC.
