Requirements:

Always use the boat’s tested weight.
A truck is eligible only if its towing capacity is greater than or equal to the boat’s tested weight.
Never recommend a truck whose towing capacity is below the boat’s tested weight.
Among all eligible trucks, return the lowest-cost one.

Algorithm:

Compare the boat’s tested weight against each truck’s towing capacity.
Filter out all trucks that cannot tow the boat.
From the remaining trucks, select the one with the lowest price.

Example:
For a boat with a tested weight of 5,001 lbs:

A truck with a 5,000-lb towing capacity is not eligible.
A truck with a 7,000-lb towing capacity is eligible.
If the 7,000-lb truck is the cheapest eligible option, it should be recommended.